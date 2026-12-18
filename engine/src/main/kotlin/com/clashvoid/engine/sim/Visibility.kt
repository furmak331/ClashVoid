package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.math.segmentIntersectsCircle

/**
 * The one sight rule in ClashVoid — used by every unit, building and core, both for picking a
 * target and for shooting it:
 *
 *   You can see a target if it's within arm's reach ([Rules.CLOSE_SIGHT]),
 *   or if no smoke cloud sits on the straight line between you.
 *
 * So smoke hides a push from the core's guns at range, but the fight at the core's base is
 * point-blank and visible. That keeps smoke strong without making it a "win button".
 *
 * Cost: O(S) for S active smokes (usually 0–2).
 */
internal fun canSee(observer: Entity, target: Entity, smokes: List<Smoke>): Boolean {
    if (observer.isWithinGap(target, Rules.CLOSE_SIGHT)) return true
    // Kotlin note: `none { }` is true if the condition holds for no element of the list.
    return smokes.none { smoke ->
        segmentIntersectsCircle(observer.position, target.position, smoke.center, smoke.radius)
    }
}
