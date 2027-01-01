package com.aistudio.occollection.shimeji

import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.random.Random

/**
 * Extensible character IDs for multi-Shimeji desktop companionship (ready to scale up to 8+ roles).
 */
object ShimejiRoleIds {
    const val ROLE_A = "role_a"
    const val ROLE_B = "role_b"
    const val ROLE_C = "role_c"
    const val ROLE_D = "role_d"

    val defaultOrder: List<String> = listOf(ROLE_A, ROLE_B, ROLE_C, ROLE_D)

    @Volatile
    private var customNames: Map<String, String> = emptyMap()

    @Volatile
    private var extraRoleOrder: List<String> = emptyList()

    fun syncCustomRoles(
        names: Map<String, String>,
        extraIds: List<String> = extraRoleOrder,
    ) {
        customNames = names.toMap()
        extraRoleOrder = extraIds.distinct()
    }

    fun allKnownRoles(): List<String> = (defaultOrder + extraRoleOrder).distinct()

    fun currentCustomNames(): Map<String, String> = customNames

    fun displayName(roleId: String): String {
        customNames[roleId]?.takeIf { it.isNotBlank() }?.let { return it }
        return when (roleId) {
            ROLE_A -> "角色 1"
            ROLE_B -> "角色 2"
            ROLE_C -> "角色 3"
            ROLE_D -> "角色 4"
            else -> {
                if (roleId.startsWith("role_")) {
                    val suffix = roleId.removePrefix("role_")
                    val num = suffix.toIntOrNull()
                    if (num != null) "角色 $num" else suffix
                } else {
                    roleId
                }
            }
        }
    }

    /**
     * Canonical order-independent pair key (e.g. role_a__role_c) so bidirectional hugs share one sprite set.
     */
    fun pairKey(roleOne: String, roleTwo: String): String =
        if (roleOne <= roleTwo) "${roleOne}__$roleTwo" else "${roleTwo}__$roleOne"
}

/**
 * Returns the maximum number of simultaneous hug initiators/pairs allowed for [activeRoleCount] summoned pets:
 * 2 -> 1, 3 -> 1, 4 -> 2, 5 -> 2, 6 -> 3, 7 -> 3, 8 -> 4, etc.
 */
fun maxConcurrentHugInitiators(activeRoleCount: Int): Int = (activeRoleCount.coerceAtLeast(0)) / 2

/**
 * Targeted interaction signals addressed strictly to a single recipient character.
 */
enum class ShimejiSignalType {
    /** Sender stays in place and asks targetRoleId to come over for a hug interaction. */
    REQUEST_HUG,

    /** Responder notifies initiator that it has arrived and both should begin hugging. */
    ARRIVED_FOR_HUG,

    /** Cancels an active waiting/approaching/hugging state (e.g. if user picks up either pet). */
    CANCEL_INTERACTION,
}

data class ShimejiSignal(
    val id: Long,
    val fromRoleId: String,
    val targetRoleId: String,
    val type: ShimejiSignalType,
    val targetX: Float = 0f,
    val targetY: Float = 0f,
    val expiresAtMs: Long = Long.MAX_VALUE,
)

data class ActiveHugReservation(
    val initiatorRoleId: String,
    val targetRoleId: String,
    val expiresAtMs: Long,
    val hugging: Boolean = false,
)

data class ShimejiRoleSnapshot(
    val roleId: String,
    val xPx: Float,
    val yPx: Float,
    val anchor: ShimejiAnchor,
    val animState: ShimejiAnimState,
) {
    val isAvailableForInteraction: Boolean
        get() =
            anchor == ShimejiAnchor.FLOOR &&
                animState != ShimejiAnimState.APPEAR &&
                animState != ShimejiAnimState.SLEEP &&
                animState != ShimejiAnimState.PICK_UP &&
                animState != ShimejiAnimState.STRUGGLE &&
                animState != ShimejiAnimState.INTERACT_WAIT &&
                animState != ShimejiAnimState.APPROACH_TARGET &&
                animState != ShimejiAnimState.HUG
}

/**
 * Point-to-point mailbox bus + atomic mutual-exclusion reservation table for N-character (up to 8+) bidirectional hugs.
 *
 * Guarantees:
 * - Concurrent active initiators/pairs NEVER exceed floor(activeRoleCount / 2)
 *   (3 -> 1, 4 -> 2, 5 -> 2, 6 -> 3, 8 -> 4).
 * - No character can simultaneously participate in two pairs or be targeted while already paired.
 * - Any free character can bidirectionally initiate toward any other free character.
 */
class ShimejiSignalBus {
    private val seq = AtomicLong(1L)
    private val mailboxes = HashMap<String, ArrayDeque<ShimejiSignal>>()
    private val snapshots = HashMap<String, ShimejiRoleSnapshot>()
    private val activeReservations = HashMap<String, ActiveHugReservation>()
    private val activeRoleOrder = LinkedHashSet<String>()

    @Synchronized
    fun setActiveRoles(roleIds: Collection<String>) {
        activeRoleOrder.clear()
        activeRoleOrder.addAll(roleIds)
        val iterator = activeReservations.entries.iterator()
        while (iterator.hasNext()) {
            val res = iterator.next().value
            if (res.initiatorRoleId !in activeRoleOrder || res.targetRoleId !in activeRoleOrder) {
                iterator.remove()
            }
        }
    }

    @Synchronized
    fun getActiveRoles(): List<String> = activeRoleOrder.toList()

    @Synchronized
    fun updateSnapshot(snapshot: ShimejiRoleSnapshot) {
        snapshots[snapshot.roleId] = snapshot
        if (activeRoleOrder.isEmpty() || snapshot.roleId in activeRoleOrder) {
            activeRoleOrder.add(snapshot.roleId)
        }
    }

    @Synchronized
    fun getSnapshot(roleId: String): ShimejiRoleSnapshot? = snapshots[roleId]

    @Synchronized
    fun removeRole(roleId: String) {
        snapshots.remove(roleId)
        mailboxes.remove(roleId)
        activeRoleOrder.remove(roleId)
        releasePairForLocked(roleId)
    }

    @Synchronized
    private fun pruneExpiredLocked(nowMs: Long) {
        val iter = activeReservations.entries.iterator()
        while (iter.hasNext()) {
            if (iter.next().value.expiresAtMs <= nowMs) {
                iter.remove()
            }
        }
    }

    @Synchronized
    private fun busyRolesLocked(nowMs: Long): Set<String> {
        pruneExpiredLocked(nowMs)
        val busy = HashSet<String>(activeReservations.size * 2)
        activeReservations.values.forEach { res ->
            busy.add(res.initiatorRoleId)
            busy.add(res.targetRoleId)
        }
        return busy
    }

    @Synchronized
    fun isRoleReserved(roleId: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        roleId in busyRolesLocked(nowMs)

    @Synchronized
    fun activePairCount(nowMs: Long = System.currentTimeMillis()): Int {
        pruneExpiredLocked(nowMs)
        return activeReservations.size
    }

    @Synchronized
    fun getActivePartnerFor(roleId: String, nowMs: Long = System.currentTimeMillis()): String? {
        pruneExpiredLocked(nowMs)
        activeReservations.values.forEach { res ->
            if (res.initiatorRoleId == roleId) return res.targetRoleId
            if (res.targetRoleId == roleId) return res.initiatorRoleId
        }
        return null
    }

    @Synchronized
    fun markPairHugging(
        roleOne: String,
        roleTwo: String,
        durationMs: Long = 5_000L,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        pruneExpiredLocked(nowMs)
        val matchKey =
            activeReservations.entries.firstOrNull { (_, r) ->
                (r.initiatorRoleId == roleOne && r.targetRoleId == roleTwo) ||
                    (r.initiatorRoleId == roleTwo && r.targetRoleId == roleOne)
            }?.key
        if (matchKey != null) {
            val prev = activeReservations[matchKey]!!
            activeReservations[matchKey] = prev.copy(hugging = true, expiresAtMs = nowMs + durationMs)
        }
    }

    @Synchronized
    fun releasePairFor(roleId: String) {
        releasePairForLocked(roleId)
    }

    private fun releasePairForLocked(roleId: String) {
        val iter = activeReservations.entries.iterator()
        while (iter.hasNext()) {
            val res = iter.next().value
            if (res.initiatorRoleId == roleId || res.targetRoleId == roleId) {
                iter.remove()
            }
        }
    }

    /**
     * Atomically reserves a mutually exclusive bidirectional hug pair `(initiatorRoleId, targetRoleId)`
     * ONLY if:
     * 1) active pair count < floor(activeRoleCount / 2)
     * 2) neither role is already reserved (as initiator OR target)
     * 3) both roles are registered and free on the floor (when [requireFloorSnapshots] is true)
     */
    @Synchronized
    fun tryReserveAndSendHugRequest(
        initiatorRoleId: String,
        targetRoleId: String,
        targetX: Float,
        targetY: Float,
        ttlMs: Long = 10_000L,
        nowMs: Long = System.currentTimeMillis(),
        requireFloorSnapshots: Boolean = true,
        activeRoleCountOverride: Int? = null,
    ): ShimejiSignal? {
        if (initiatorRoleId == targetRoleId) return null
        pruneExpiredLocked(nowMs)

        val effectiveCount =
            activeRoleCountOverride ?: maxOf(activeRoleOrder.size, snapshots.size)
        val maxPairs = maxConcurrentHugInitiators(effectiveCount)
        if (activeReservations.size >= maxPairs) return null

        val busy = busyRolesLocked(nowMs)
        if (initiatorRoleId in busy || targetRoleId in busy) return null

        if (requireFloorSnapshots) {
            val initSnap = snapshots[initiatorRoleId] ?: return null
            val targetSnap = snapshots[targetRoleId] ?: return null
            if (!initSnap.isAvailableForInteraction || !targetSnap.isAvailableForInteraction) return null
        }

        activeReservations[initiatorRoleId] =
            ActiveHugReservation(
                initiatorRoleId = initiatorRoleId,
                targetRoleId = targetRoleId,
                expiresAtMs = nowMs + ttlMs,
                hugging = false,
            )

        return send(
            fromRoleId = initiatorRoleId,
            targetRoleId = targetRoleId,
            type = ShimejiSignalType.REQUEST_HUG,
            targetX = targetX,
            targetY = targetY,
            ttlMs = ttlMs,
            nowMs = nowMs,
        )
    }

    @Synchronized
    fun send(
        fromRoleId: String,
        targetRoleId: String,
        type: ShimejiSignalType,
        targetX: Float = 0f,
        targetY: Float = 0f,
        ttlMs: Long = 8_000L,
        nowMs: Long = System.currentTimeMillis(),
    ): ShimejiSignal {
        if (type == ShimejiSignalType.CANCEL_INTERACTION) {
            releasePairForLocked(fromRoleId)
            releasePairForLocked(targetRoleId)
        } else if (type == ShimejiSignalType.ARRIVED_FOR_HUG) {
            markPairHugging(fromRoleId, targetRoleId, durationMs = 5_000L, nowMs = nowMs)
        }
        val signal =
            ShimejiSignal(
                id = seq.getAndIncrement(),
                fromRoleId = fromRoleId,
                targetRoleId = targetRoleId,
                type = type,
                targetX = targetX,
                targetY = targetY,
                expiresAtMs = if (ttlMs <= 0L) Long.MAX_VALUE else nowMs + ttlMs,
            )
        val queue = mailboxes.getOrPut(targetRoleId) { ArrayDeque() }
        if (queue.size >= 16) queue.removeFirst()
        queue.addLast(signal)
        return signal
    }

    @Synchronized
    fun pollNextFor(
        roleId: String,
        nowMs: Long = System.currentTimeMillis(),
    ): ShimejiSignal? {
        val queue = mailboxes[roleId] ?: return null
        while (queue.isNotEmpty()) {
            val head = queue.removeFirst()
            if (head.expiresAtMs >= nowMs) {
                return head
            }
        }
        return null
    }

    @Synchronized
    fun pendingCountFor(roleId: String): Int = mailboxes[roleId]?.size ?: 0

    @Synchronized
    fun clearAll() {
        mailboxes.clear()
        snapshots.clear()
        activeReservations.clear()
        activeRoleOrder.clear()
    }
}

/**
 * Coordinates bidirectional probabilistic multi-role hug interactions via [ShimejiSignalBus].
 * Any summoned free character can initiate toward any other free character while enforcing
 * floor(N / 2) concurrent pairs and strict mutual exclusion.
 */
class ShimejiDuoCoordinator(
    val bus: ShimejiSignalBus = ShimejiSignalBus(),
    private val random: Random = Random.Default,
) {
    private var evalAccumSec = 0f
    private var defaultCooldownSec = 6f
    private val roleCooldownSec = HashMap<String, Float>()

    /**
     * Ticks cooldowns for all roles and probabilistically starts a bidirectional hug pair
     * between [initiatorRoleId] and one free candidate from [candidateTargetRoleIds].
     *
     * Returns the selected `targetRoleId` if a signal was atomically reserved and sent, else `null`.
     */
    fun tickInitiatorCheck(
        dt: Float,
        initiatorRoleId: String,
        candidateTargetRoleIds: List<String>,
        activeRoleCount: Int,
        hugProbability: Float,
        minDistancePx: Float,
        maxDistancePx: Float,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val cd = roleCooldownSec[initiatorRoleId] ?: defaultCooldownSec
        if (cd > 0f) {
            roleCooldownSec[initiatorRoleId] = (cd - dt).coerceAtLeast(0f)
            return null
        }
        if (hugProbability <= 0.001f || candidateTargetRoleIds.isEmpty()) return null
        if (bus.activePairCount(nowMs) >= maxConcurrentHugInitiators(activeRoleCount)) return null
        if (bus.isRoleReserved(initiatorRoleId, nowMs)) return null

        evalAccumSec += dt
        if (evalAccumSec < 2.2f) return null
        evalAccumSec = 0f

        val initiator = bus.getSnapshot(initiatorRoleId) ?: return null
        if (!initiator.isAvailableForInteraction) return null

        val freeTargets =
            candidateTargetRoleIds.filter { tid ->
                tid != initiatorRoleId &&
                    !bus.isRoleReserved(tid, nowMs) &&
                    bus.getSnapshot(tid)?.let { snap ->
                        val dx = abs(initiator.xPx - snap.xPx)
                        snap.isAvailableForInteraction && dx in minDistancePx..maxDistancePx
                    } == true
            }
        if (freeTargets.isEmpty()) return null

        // Scale per-role roll slightly when many roles are on screen so pairs happen at a natural cozy pace
        val perRoleProb = (hugProbability / maxOf(1f, activeRoleCount * 0.5f)).coerceIn(0f, 1f)
        if (random.nextFloat() < perRoleProb) {
            val chosen = freeTargets[random.nextInt(freeTargets.size)]
            val signal =
                bus.tryReserveAndSendHugRequest(
                    initiatorRoleId = initiatorRoleId,
                    targetRoleId = chosen,
                    targetX = initiator.xPx,
                    targetY = initiator.yPx,
                    ttlMs = 10_000L,
                    nowMs = nowMs,
                    requireFloorSnapshots = true,
                    activeRoleCountOverride = activeRoleCount,
                )
            if (signal != null) {
                val nextCd = 16f + random.nextFloat() * 14f
                roleCooldownSec[initiatorRoleId] = nextCd
                roleCooldownSec[chosen] = nextCd * 0.7f
                return chosen
            }
        }
        return null
    }

    /**
     * Backward-compatible single-target overload.
     */
    fun tickInitiatorCheck(
        dt: Float,
        initiatorRoleId: String,
        targetRoleId: String,
        hugProbability: Float,
        minDistancePx: Float,
        maxDistancePx: Float,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean =
        tickInitiatorCheck(
            dt = dt,
            initiatorRoleId = initiatorRoleId,
            candidateTargetRoleIds = listOf(targetRoleId),
            activeRoleCount = 2,
            hugProbability = hugProbability,
            minDistancePx = minDistancePx,
            maxDistancePx = maxDistancePx,
            nowMs = nowMs,
        ) != null

    /**
     * Manual trigger from the double-tap menu: picks a free partner and atomically reserves the pair.
     */
    fun triggerManualHugFrom(
        initiatorRoleId: String,
        candidateTargetRoleIds: List<String>,
        activeRoleCount: Int,
        fallbackFloorY: Float,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        if (bus.activePairCount(nowMs) >= maxConcurrentHugInitiators(activeRoleCount)) return null
        if (bus.isRoleReserved(initiatorRoleId, nowMs)) return null
        val initSnap = bus.getSnapshot(initiatorRoleId) ?: return null
        val target =
            candidateTargetRoleIds.firstOrNull { tid ->
                tid != initiatorRoleId && !bus.isRoleReserved(tid, nowMs)
            } ?: return null
        val signal =
            bus.tryReserveAndSendHugRequest(
                initiatorRoleId = initiatorRoleId,
                targetRoleId = target,
                targetX = initSnap.xPx,
                targetY = fallbackFloorY,
                ttlMs = 10_000L,
                nowMs = nowMs,
                requireFloorSnapshots = false,
                activeRoleCountOverride = activeRoleCount,
            )
        return if (signal != null) target else null
    }

    fun resetCooldown(roleId: String? = null, seconds: Float = 16f) {
        val clamped = seconds.coerceAtLeast(0f)
        if (roleId != null) {
            roleCooldownSec[roleId] = clamped
        } else {
            defaultCooldownSec = clamped
            roleCooldownSec.clear()
        }
        evalAccumSec = 0f
    }
}
