package com.example.solver

import com.example.timer.cube.CubeColor
import com.example.timer.cube.CubeState

/**
 * Pure-Kotlin optimal 2×2 Rubik's Cube solver (≤ 11 HTM moves) using
 * meet-in-the-middle bidirectional BFS with the DBL corner fixed.
 *
 * Move transition tables are derived directly from [CubeState] so corner indexing
 * and orientation always match the renderer and validator exactly.
 */
object TwoByTwoSolverEngine {

    private val moveTokens = arrayOf("U", "U'", "U2", "R", "R'", "R2", "F", "F'", "F2")
    private val moveInverse = intArrayOf(1, 0, 2, 4, 3, 5, 7, 6, 8)
    private val moveFace = intArrayOf(0, 0, 0, 1, 1, 1, 2, 2, 2)

    // Opposite colors on a standard 2x2 cube
    private val opposites = mapOf(
        CubeColor.WHITE to CubeColor.YELLOW,
        CubeColor.YELLOW to CubeColor.WHITE,
        CubeColor.RED to CubeColor.ORANGE,
        CubeColor.ORANGE to CubeColor.RED,
        CubeColor.GREEN to CubeColor.BLUE,
        CubeColor.BLUE to CubeColor.GREEN,
    )

    // For each of the 9 moves: newPerm[dst] = oldCornerAtSrc, twistAdd[dst] = deltaOrient
    private val permTable: Array<IntArray>
    private val twistTable: Array<IntArray>

    // Solved state encoded key (corners 0..6 in place, all orientations 0)
    private val solvedKey: Long

    // Lazy depth-5 reverse table: key -> packed (lastMoveFromGoalToHere, prevKey)
    // Storing only moveId (0..8) keeps memory minimal (~1MB). Depth 0 uses sentinel -1.
    @Volatile
    private var backTable: HashMap<Long, Byte>? = null

    init {
        val solved = CubeState.solved(2)
        val solvedCorners = Array(8) { idx ->
            CubeValidator.corners2[idx].map { solved.getSticker(it.face, it.row, it.col) }
        }
        val solvedSets = solvedCorners.map { it.toSet() }
        val primaryColor = Array(8) { idx -> solvedCorners[idx][0] }

        permTable = Array(9) { m ->
            val moved = solved.applyScramble(moveTokens[m])
            val p = IntArray(7)
            for (dst in 0 until 7) {
                val colors = CubeValidator.corners2[dst].map { moved.getSticker(it.face, it.row, it.col) }
                p[dst] = solvedSets.indexOf(colors.toSet())
            }
            p
        }
        twistTable = Array(9) { m ->
            val moved = solved.applyScramble(moveTokens[m])
            val t = IntArray(7)
            for (dst in 0 until 7) {
                val colors = CubeValidator.corners2[dst].map { moved.getSticker(it.face, it.row, it.col) }
                val home = permTable[m][dst]
                t[dst] = colors.indexOf(primaryColor[home])
            }
            t
        }
        solvedKey = pack(IntArray(7) { it }, IntArray(7))
    }

    private fun ensureBackTable(): HashMap<Long, Byte> {
        backTable?.let { return it }
        synchronized(this) {
            backTable?.let { return it }
            val table = HashMap<Long, Byte>(16384)
            val queue = ArrayList<Long>(16384)
            val faces = ArrayList<Byte>(16384)
            table[solvedKey] = (-1).toByte()
            queue.add(solvedKey)
            faces.add((-1).toByte())

            var levelStart = 0
            var levelEnd = 1
            val permBuf = IntArray(7)
            val twistBuf = IntArray(7)
            val nextPerm = IntArray(7)
            val nextTwist = IntArray(7)

            // Expand 5 moves outward from solved. Entry stores moveId that takes you *toward* solved.
            for (depth in 1..5) {
                for (i in levelStart until levelEnd) {
                    val key = queue[i]
                    val prevFace = faces[i].toInt()
                    unpack(key, permBuf, twistBuf)
                    for (m in 0 until 9) {
                        if (moveFace[m] == prevFace) continue
                        val nextKey = applyMovePacked(permBuf, twistBuf, m, nextPerm, nextTwist)
                        if (!table.containsKey(nextKey)) {
                            table[nextKey] = moveInverse[m].toByte()
                            if (depth < 5) {
                                queue.add(nextKey)
                                faces.add(moveFace[m].toByte())
                            }
                        }
                    }
                }
                levelStart = levelEnd
                levelEnd = queue.size
            }
            backTable = table
            return table
        }
    }

    private fun reconstructFromBack(startKey: Long, back: HashMap<Long, Byte>): List<String> {
        val result = ArrayList<String>()
        var cur = startKey
        val p = IntArray(7)
        val t = IntArray(7)
        val np = IntArray(7)
        val nt = IntArray(7)
        var guard = 0
        while (cur != solvedKey && guard < 12) {
            val moveId = back[cur]?.toInt() ?: break
            if (moveId !in 0..8) break
            result.add(moveTokens[moveId])
            unpack(cur, p, t)
            cur = applyMovePacked(p, t, moveId, np, nt)
            guard++
        }
        return result
    }

    /** Public helper used cleanly by [solveWithParents] (replaces unused overload). */
    fun solveClean(state: CubeState): List<String>? {
        if (state.size != 2) return null
        if (state.isSolved()) return emptyList()

        val startKey = encodeState(state) ?: return null
        if (startKey == solvedKey) return emptyList()

        val back = ensureBackTable()
        if (back.containsKey(startKey)) {
            return reconstructFromBack(startKey, back)
        }

        val visited = HashSet<Long>(8192)
        val keys = ArrayList<Long>(8192)
        val parents = ArrayList<Int>(8192)
        val parentMoves = ArrayList<Byte>(8192)
        val lastFace = ArrayList<Byte>(8192)

        visited.add(startKey)
        keys.add(startKey)
        parents.add(-1)
        parentMoves.add((-1).toByte())
        lastFace.add((-1).toByte())

        var levelStart = 0
        var levelEnd = 1
        val permBuf = IntArray(7)
        val twistBuf = IntArray(7)
        val nextPerm = IntArray(7)
        val nextTwist = IntArray(7)

        for (depth in 1..6) {
            for (idx in levelStart until levelEnd) {
                val key = keys[idx]
                val prevFace = lastFace[idx].toInt()
                unpack(key, permBuf, twistBuf)
                for (m in 0 until 9) {
                    if (moveFace[m] == prevFace) continue
                    val nextKey = applyMovePacked(permBuf, twistBuf, m, nextPerm, nextTwist)
                    if (!visited.add(nextKey)) continue

                    if (back.containsKey(nextKey)) {
                        val fwd = ArrayList<String>(depth)
                        fwd.add(moveTokens[m])
                        var curIdx = idx
                        while (curIdx > 0) {
                            fwd.add(moveTokens[parentMoves[curIdx].toInt()])
                            curIdx = parents[curIdx]
                        }
                        fwd.reverse()
                        val bwd = reconstructFromBack(nextKey, back)
                        return fwd + bwd
                    }

                    if (depth < 6) {
                        keys.add(nextKey)
                        parents.add(idx)
                        parentMoves.add(m.toByte())
                        lastFace.add(moveFace[m].toByte())
                    }
                }
            }
            levelStart = levelEnd
            levelEnd = keys.size
        }
        return null
    }

    private fun encodeState(state: CubeState): Long? {
        val dbl = CubeValidator.corners2[7].map { state.getSticker(it.face, it.row, it.col) }
        val dCol = dbl[0]
        val bCol = dbl[1]
        val lCol = dbl[2]
        val uCol = opposites[dCol] ?: return null
        val fCol = opposites[bCol] ?: return null
        val rCol = opposites[lCol] ?: return null

        val homeSets = listOf(
            setOf(uCol, rCol, fCol), // 0: URF
            setOf(uCol, fCol, lCol), // 1: UFL
            setOf(uCol, lCol, bCol), // 2: ULB
            setOf(uCol, bCol, rCol), // 3: UBR
            setOf(dCol, fCol, rCol), // 4: DFR
            setOf(dCol, lCol, fCol), // 5: DLF
            setOf(dCol, rCol, bCol), // 6: DRB
        )
        val homePrimary = arrayOf(uCol, uCol, uCol, uCol, dCol, dCol, dCol)

        val perm = IntArray(7)
        val twist = IntArray(7)
        for (i in 0 until 7) {
            val colors = CubeValidator.corners2[i].map { state.getSticker(it.face, it.row, it.col) }
            val homeIdx = homeSets.indexOf(colors.toSet())
            if (homeIdx < 0) return null
            perm[i] = homeIdx
            val t = colors.indexOf(homePrimary[homeIdx])
            if (t < 0) return null
            twist[i] = t
        }
        return pack(perm, twist)
    }

    private fun applyMovePacked(
        perm: IntArray,
        twist: IntArray,
        moveId: Int,
        outPerm: IntArray,
        outTwist: IntArray,
    ): Long {
        val mp = permTable[moveId]
        val mt = twistTable[moveId]
        for (dst in 0 until 7) {
            val src = mp[dst]
            outPerm[dst] = perm[src]
            outTwist[dst] = (twist[src] + mt[dst]) % 3
        }
        return pack(outPerm, outTwist)
    }

    private fun pack(perm: IntArray, twist: IntArray): Long {
        var key = 0L
        for (i in 0 until 7) {
            key = key or ((perm[i].toLong() and 0x7L) shl (i * 3))
        }
        for (i in 0 until 7) {
            key = key or ((twist[i].toLong() and 0x3L) shl (21 + i * 2))
        }
        return key
    }

    private fun unpack(key: Long, outPerm: IntArray, outTwist: IntArray) {
        for (i in 0 until 7) {
            outPerm[i] = ((key ushr (i * 3)) and 0x7L).toInt()
        }
        for (i in 0 until 7) {
            outTwist[i] = ((key ushr (21 + i * 2)) and 0x3L).toInt()
        }
    }
}
