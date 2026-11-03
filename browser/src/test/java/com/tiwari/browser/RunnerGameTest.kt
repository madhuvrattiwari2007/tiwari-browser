package com.tiwari.browser

import java.util.Random
import org.junit.Assert.*
import org.junit.Test

class RunnerGameTest {
    private fun g() = RunnerGame(Random(7))
    private fun run(game: RunnerGame, secs: Float, dt: Float = 0.016f) { var t = 0f; while (t < secs && game.state == RunnerGame.State.RUNNING) { game.step(dt); t += dt } }
    @Test fun readyUntilFirstJumpAndNothingMovesBefore() { val x = g(); x.step(1f); assertEquals(RunnerGame.State.READY, x.state); assertEquals(0f, x.dist, 0f); x.jump(); assertEquals(RunnerGame.State.RUNNING, x.state) }
    @Test fun jumpGoesUpAndLandsBackOnTheGround() { val x = g(); x.jump(); x.step(0.05f); assertTrue(x.y > 0f); var top = 0f; repeat(80) { x.step(0.016f); top = maxOf(top, x.y) }; assertEquals(0f, x.y, 0f); assertTrue("peak $top", top > 120f && top < 200f) }
    @Test fun noDoubleJumpInTheAir() { val x = g(); x.jump(); x.step(0.1f); val vy = x.vy; x.jump(); assertEquals(vy, x.vy, 0f) }
    @Test fun standingStillHitsTheFirstBlockAndEndsTheGame() { val x = g(); x.jump(); run(x, 12f); assertEquals(RunnerGame.State.OVER, x.state); assertTrue(x.best >= x.score) }
    @Test fun pressingAgainAfterGameOverStartsAFreshGame() { val x = g(); x.jump(); run(x, 12f); assertEquals(RunnerGame.State.OVER, x.state); val b = x.best; x.jump(); assertEquals(RunnerGame.State.READY, x.state); assertEquals(0, x.score); assertTrue(x.blocks.isEmpty()); assertEquals(b, x.best) }
    @Test fun aHugeStepIsCappedSoPauseNeverJumpsTheGameAhead() { val x = g(); x.jump(); val d0 = x.dist; x.step(30f); assertTrue(x.dist - d0 <= RunnerGame.MAX_SPEED * RunnerGame.MAX_STEP + 1f); x.step(Float.NaN); x.step(-1f) }
    @Test fun speedGrowsButIsCapped() { val x = RunnerGame(Random(1)); x.jump(); var t = 0; while (t < 20000 && x.state == RunnerGame.State.RUNNING) { x.step(0.05f); t++; if (x.state == RunnerGame.State.OVER) break }; assertTrue(x.speed <= RunnerGame.MAX_SPEED); assertTrue(x.speed >= RunnerGame.START_SPEED) }
    /** A simple bot that jumps when a block is near must be able to survive a long run: the gaps leave room to land and jump again. */
    @Test fun aWellTimedPlayerCanKeepGoing() {
        for (seed in 1L..5L) {
            val x = RunnerGame(Random(seed)); x.jump()
            var t = 0f
            while (t < 60f && x.state == RunnerGame.State.RUNNING) {
                val near = x.blocks.firstOrNull { it.x + it.w > RunnerGame.RUNNER_X && it.x - RunnerGame.RUNNER_X < x.speed * 0.2f + 20f }
                if (near != null && x.y == 0f) x.jump()
                x.step(0.008f); t += 0.008f
            }
            assertEquals("seed $seed", RunnerGame.State.RUNNING, x.state)
        }
    }
}
