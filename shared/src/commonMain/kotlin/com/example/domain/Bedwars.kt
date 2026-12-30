package com.example.domain

import kotlin.math.abs
import kotlin.random.Random

/**
 * Two islands, two beds, nothing in between but what one builds. Whoever has a bed comes back; without one the next fall
 * is the last. Ten ticks make a second; everything happens in [tick] or in an order of the player, so a game can be played
 * through without a screen.
 */
class Bedwars(val level: Level = Level.NORMAL, seed: Int = 1) {

    /** How quickly the other one makes up its mind, how well it hits, and how long it gathers before it comes. */
    enum class Level(val pause: Int, val slip: Float, val saves: Int, val rest: Int) { EASY(8, .5f, 8, 350), NORMAL(3, .2f, 10, 220), HARD(1, .1f, 12, 140) }

    enum class Tile { VOID, GRASS, STONE, WOOL_BLUE, WOOL_RED }
    enum class Happening { BUILT, HIT, FELL, DIED, BED_HIT, BED_GONE, BOUGHT, EMERALD, BACK, WON, LOST }
    enum class Ware(val iron: Int, val emerald: Int) { WOOL(4, 0), SWORD(10, 0), GEM_SWORD(0, 2), COVER(8, 0), ARMOR(0, 3) }

    class Event(val what: Happening, val at: Pair<Int, Int>, val blue: Boolean, val tick: Int)

    class Fighter(val blue: Boolean, val homeX: Int, val homeY: Int) {
        var x = homeX
        var y = homeY
        var fromX = x
        var fromY = y
        /** Ticks until the step is done, and how many it takes in all. */
        var stepLeft = 0
        var stepWhole = 1
        var hp = FULL_HP
        var iron = 0
        var emerald = 0
        var wool = 0
        var sword = 0
        var armor = false
        var faceX = if (blue) 1 else -1
        var faceY = 0
        var swing = 0
        var hurt = 0
        /** Ticks until one is back; 0 while alive. */
        var gone = 0
        var bed = true
        /** Blows that the wool around the bed still takes. */
        var cover = 2
        var out = false

        val alive get() = gone == 0 && !out

        /** Where one is seen between two tiles, 0 at the start of the step and 1 at its end. */
        fun along(part: Float = 0f) = if (stepLeft == 0) 1f else (1f - (stepLeft - part) / stepWhole).coerceIn(0f, 1f)
    }

    private val random = Random(seed)
    val blue = Fighter(true, 2, 3)
    val red = Fighter(false, W - 3, 3).apply { cover = 2 + level.ordinal; armor = level == Level.HARD; sword = if (level == Level.HARD) 1 else 0 }
    private val tiles = Array(W * H) { i ->
        val x = i % W
        val y = i / W
        when {
            x <= 3 && y in 1..5 && !(x == 3 && (y == 1 || y == 5)) -> Tile.GRASS
            x >= W - 4 && y in 1..5 && !(x == W - 4 && (y == 1 || y == 5)) -> Tile.GRASS
            x in 7..9 && y in 2..4 -> Tile.STONE
            else -> Tile.VOID
        }
    }

    var ticks = 0
        private set
    /** Emeralds that lie in the middle. */
    var gems = 1
        private set
    var winner: Boolean? = null
        private set
    val events = ArrayDeque<Event>()
    /** Where the player walks to by itself, or what it goes for. */
    var goal: Pair<Int, Int>? = null
        private set
    private var waits = 0
    /** How long it has been at home; after the first time it comes again sooner. */
    private var rested = 0

    fun tile(x: Int, y: Int) = if (x in 0 until W && y in 0 until H) tiles[y * W + x] else Tile.VOID
    fun bedOf(blue: Boolean) = if (blue) BLUE_BED else RED_BED
    fun ironOf(blue: Boolean) = if (blue) 1 to 1 else W - 2 to 1
    private fun other(f: Fighter) = if (f.blue) red else blue
    private fun atHome(f: Fighter) = if (f.blue) f.x <= 3 else f.x >= W - 4
    private fun tell(what: Happening, x: Int, y: Int, blue: Boolean) {
        events.addLast(Event(what, x to y, blue, ticks))
        while (events.size > 24) events.removeFirst()
    }

    private fun beside(ax: Int, ay: Int, bx: Int, by: Int) = maxOf(abs(ax - bx), abs(ay - by)) == 1

    /** Beds and the ovens for iron stand where nobody can. */
    private fun blocked(x: Int, y: Int) = (x to y).let { it == BLUE_BED && blue.bed || it == RED_BED && red.bed || it == ironOf(true) || it == ironOf(false) }

    // ---- Orders ----

    fun walk(dx: Int, dy: Int): Boolean {
        goal = null
        return step(blue, dx, dy)
    }

    /** Goes there; to the other one or its bed it goes to strike, again and again until told otherwise. */
    fun go(x: Int, y: Int) {
        goal = (x to y).takeIf { x in 0 until W && y in 0 until H && it != blue.x to blue.y }
    }

    fun strike(): Boolean = strike(blue)
    fun buy(ware: Ware): Boolean = buy(blue, ware)

    /** Whether it would still be of use. */
    fun wants(ware: Ware, f: Fighter = blue) = when (ware) {
        Ware.WOOL -> true
        Ware.SWORD -> f.sword < 1
        Ware.GEM_SWORD -> f.sword < 2
        Ware.ARMOR -> !f.armor
        Ware.COVER -> f.bed && f.cover < COVER_HITS
    }

    fun canBuy(ware: Ware, f: Fighter = blue) = f.alive && atHome(f) && wants(ware, f) && f.iron >= ware.iron && f.emerald >= ware.emerald

    // ---- What happens ----

    private fun buy(f: Fighter, ware: Ware): Boolean {
        if (!canBuy(ware, f)) return false
        f.iron -= ware.iron
        f.emerald -= ware.emerald
        when (ware) {
            Ware.WOOL -> f.wool += 4
            Ware.SWORD -> f.sword = 1
            Ware.GEM_SWORD -> f.sword = 2
            Ware.COVER -> f.cover = COVER_HITS
            Ware.ARMOR -> f.armor = true
        }
        tell(Happening.BOUGHT, f.x, f.y, f.blue)
        return true
    }

    private fun step(f: Fighter, dx: Int, dy: Int): Boolean {
        if (!f.alive || f.stepLeft > 0 || winner != null || abs(dx) + abs(dy) != 1) return false
        f.faceX = dx
        f.faceY = dy
        val x = f.x + dx
        val y = f.y + dy
        if (x !in 0 until W || y !in 0 until H || blocked(x, y)) return false
        if (other(f).let { it.alive && it.x == x && it.y == y }) return false
        val build = tile(x, y) == Tile.VOID
        if (build) {
            if (f.wool == 0) return false
            f.wool--
            tiles[y * W + x] = if (f.blue) Tile.WOOL_BLUE else Tile.WOOL_RED
            tell(Happening.BUILT, x, y, f.blue)
        }
        f.fromX = f.x
        f.fromY = f.y
        f.x = x
        f.y = y
        f.stepWhole = if (build) 6 else 3
        f.stepLeft = f.stepWhole
        return true
    }

    private fun strike(f: Fighter): Boolean {
        if (!f.alive || f.swing > 0 || winner != null) return false
        f.swing = SWING_TICKS
        val foe = other(f)
        if (foe.alive && beside(f.x, f.y, foe.x, foe.y)) {
            f.faceX = (foe.x - f.x).coerceIn(-1, 1)
            f.faceY = (foe.y - f.y).coerceIn(-1, 1)
            hit(f, foe)
            return true
        }
        val bed = bedOf(!f.blue)
        if (foe.bed && beside(f.x, f.y, bed.first, bed.second)) {
            f.faceX = (bed.first - f.x).coerceIn(-1, 1)
            f.faceY = (bed.second - f.y).coerceIn(-1, 1)
            if (foe.cover > 0) {
                foe.cover--
                tell(Happening.BED_HIT, bed.first, bed.second, foe.blue)
            } else {
                foe.bed = false
                tell(Happening.BED_GONE, bed.first, bed.second, foe.blue)
                // Who lies in wait to come back has nowhere to come back to.
                if (foe.gone > 0) lost(foe)
            }
            return true
        }
        return false
    }

    private fun hit(f: Fighter, foe: Fighter) {
        foe.hp -= (3 + 2 * f.sword) * (if (foe.armor) 2 else 3) / 3
        foe.hurt = 4
        tell(Happening.HIT, foe.x, foe.y, foe.blue)
        if (foe.hp <= 0) return die(foe, Happening.DIED)
        // A blow throws one back a tile, on a narrow bridge into the deep.
        val x = foe.x + f.faceX
        val y = foe.y + f.faceY
        if (x !in 0 until W || y !in 0 until H || blocked(x, y)) return
        foe.fromX = foe.x
        foe.fromY = foe.y
        foe.x = x
        foe.y = y
        foe.stepWhole = 3
        foe.stepLeft = 3
        if (tile(x, y) == Tile.VOID) die(foe, Happening.FELL)
    }

    private fun die(f: Fighter, how: Happening) {
        tell(how, f.x, f.y, f.blue)
        val foe = other(f)
        foe.iron += f.iron / 2
        foe.emerald += f.emerald
        f.iron = 0
        f.emerald = 0
        f.wool = 0
        if (f.blue) goal = null
        if (f.bed) f.gone = BACK_TICKS else lost(f)
    }

    private fun lost(f: Fighter) {
        f.out = true
        f.gone = 0
        winner = !f.blue
        tell(if (f.blue) Happening.LOST else Happening.WON, f.x, f.y, f.blue)
    }

    fun tick() {
        if (winner != null) return
        ticks++
        if (ticks % 70 == 0 && gems < 4) gems++
        for (f in listOf(blue, red)) {
            if (f.swing > 0) f.swing--
            if (f.hurt > 0) f.hurt--
            if (f.gone > 0) {
                if (--f.gone == 0) {
                    f.x = f.homeX; f.y = f.homeY; f.fromX = f.x; f.fromY = f.y
                    f.stepLeft = 0
                    f.hp = FULL_HP
                    tell(Happening.BACK, f.x, f.y, f.blue)
                }
                continue
            }
            if (f.stepLeft > 0) f.stepLeft--
            if (!f.blue) rested = if (atHome(f)) rested + 1 else if (f.x < W / 2) level.rest / 2 else rested
            if (f.stepLeft == 0 && f.x == MIDDLE.first && f.y == MIDDLE.second && gems > 0) {
                f.emerald += gems
                gems = 0
                tell(Happening.EMERALD, f.x, f.y, f.blue)
            }
            if (atHome(f)) {
                val (ox, oy) = ironOf(f.blue)
                // The oven gives to whoever stands beside it, and a little to anyone at home.
                if (ticks % (if (beside(f.x, f.y, ox, oy)) 6 else 14) == 0 && f.iron < 64) f.iron++
                if (ticks % 20 == 0 && f.hp < FULL_HP) f.hp++
            }
        }
        if (blue.alive && blue.stepLeft == 0) follow()
        if (red.alive && red.stepLeft == 0) think()
    }

    /** The player on the way to where the finger pointed. */
    private fun follow() {
        val (gx, gy) = goal ?: return
        val foe = red.alive && red.x == gx && red.y == gy || goal == chased
        val target = if (foe) { if (!red.alive) return stop() else (red.x to red.y).also { chased = it; goal = it } } else gx to gy
        val fights = foe || target == RED_BED
        if (target == RED_BED && !red.bed) return stop()
        if (fights && beside(blue.x, blue.y, target.first, target.second)) {
            strike(blue)
            return
        }
        if (blue.x to blue.y == target) return stop()
        val next = way(blue, target, blue.wool > 0) ?: return stop()
        if (!step(blue, next.first - blue.x, next.second - blue.y)) stop()
    }

    private var chased: Pair<Int, Int>? = null
    private fun stop() {
        goal = null
        chased = null
    }

    // ---- The other one ----

    private fun think() {
        if (waits > 0) { waits--; return }
        val me = red
        val foe = blue
        val near = if (foe.alive) abs(foe.x - me.x) + abs(foe.y - me.y) else 99
        // A blow first; the slower ones miss their chance now and then.
        if (foe.alive && beside(me.x, me.y, foe.x, foe.y)) {
            if (me.swing == 0) { if (random.nextFloat() >= level.slip) strike(me); waits = level.pause }
            return
        }
        if (foe.bed && beside(me.x, me.y, BLUE_BED.first, BLUE_BED.second)) {
            if (me.swing == 0) { strike(me); waits = level.pause }
            return
        }
        if (atHome(me)) {
            if (me.wool < level.saves / 2) { if (!buy(me, Ware.WOOL) && near > 4) return moveTo(ironOf(false), beside = true) }
            if (level != Level.EASY && me.cover < 2 && me.bed) buy(me, Ware.COVER)
            buy(me, Ware.GEM_SWORD) || me.sword == 0 && level != Level.EASY && me.wool >= 6 && buy(me, Ware.SWORD)
            if (level == Level.HARD) buy(me, Ware.ARMOR)
            if (near > 4 && (rested < level.rest || me.wool < level.saves)) { if (me.wool < level.saves) buy(me, Ware.WOOL); return moveTo(ironOf(false), beside = true) }
        }
        when {
            // Whoever stands before one's own bed is dealt with first, and one without a bed is hunted down.
            near <= 3 || foe.alive && (!foe.bed || foe.x >= W - 5 && me.bed) -> moveTo(foe.x to foe.y, beside = true)
            me.wool == 0 && way(me, BLUE_BED, false) == null && way(me, MIDDLE, false) == null -> moveTo(me.homeX to me.homeY)
            gems >= 2 && me.emerald == 0 && me.x > 5 -> moveTo(MIDDLE)
            foe.bed -> moveTo(BLUE_BED, beside = true)
            else -> moveTo(MIDDLE)
        }
    }

    private fun moveTo(target: Pair<Int, Int>, beside: Boolean = false) {
        if (beside && beside(red.x, red.y, target.first, target.second)) return
        val next = way(red, target, red.wool > 0)
        if (next == null) {
            if (!atHome(red)) way(red, red.homeX to red.homeY, false)?.let { step(red, it.first - red.x, it.second - red.y) }
            waits = level.pause
            return
        }
        step(red, next.first - red.x, next.second - red.y)
        if (random.nextFloat() < level.slip) waits = level.pause
    }

    /** The next tile on the best way; what has to be built counts as a detour of two. */
    private fun way(f: Fighter, target: Pair<Int, Int>, builds: Boolean): Pair<Int, Int>? {
        val far = IntArray(W * H) { Int.MAX_VALUE }
        val open = ArrayDeque<Int>()
        val start = f.y * W + f.x
        val end = target.second * W + target.first
        // Each number holds the cost of the tile itself. From the goal back to where one stands: the first tile that touches it is the next step.
        far[end] = 0
        open.addLast(end)
        while (open.isNotEmpty()) {
            val at = open.removeFirst()
            for ((dx, dy) in SIDES) {
                val x = at % W + dx
                val y = at / W + dy
                if (x !in 0 until W || y !in 0 until H) continue
                val i = y * W + x
                if (i != start && (blocked(x, y) || tiles[i] == Tile.VOID && !builds)) continue
                val cost = far[at] + if (tiles[i] == Tile.VOID) 3 else 1
                if (cost < far[i]) {
                    far[i] = cost
                    open.addLast(i)
                }
            }
        }
        if (far[start] == Int.MAX_VALUE) return null
        return SIDES.map { (dx, dy) -> f.x + dx to f.y + dy }
            .filter { (x, y) -> x in 0 until W && y in 0 until H && far[y * W + x] != Int.MAX_VALUE && (!blocked(x, y) || x to y == target) && (builds || tile(x, y) != Tile.VOID || x to y == target) }
            .minByOrNull { (x, y) -> far[y * W + x] }
    }

    companion object {
        const val W = 17
        const val H = 7
        const val FULL_HP = 20
        const val COVER_HITS = 5
        const val SWING_TICKS = 6
        const val BACK_TICKS = 35
        val MIDDLE = 8 to 3
        val BLUE_BED = 0 to 3
        val RED_BED = W - 1 to 3
        private val SIDES = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
