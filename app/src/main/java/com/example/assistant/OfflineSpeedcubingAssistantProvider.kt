package com.example.assistant

import com.example.model.PlatformModules
import com.example.timer.cube.CubeState
import com.example.timer.cube.MoveParseResult

/**
 * Honest, deterministic offline speedcubing help provider.
 * Explicitly reports that no cloud AI model is connected and never fabricates solve statistics.
 */
class OfflineSpeedcubingAssistantProvider : AssistantProvider {
    override val modeLabel: String = "Offline Help Mode · No cloud AI model connected"
    override val isCloudConnected: Boolean = false

    val suggestedTopics: List<String> = listOf(
        "Training plan & weak areas",
        "Coach me on Method Book",
        "Cross & F2L efficiency tips",
        "Explain solver steps",
        "Why is my cube invalid?",
        "Break down my scramble",
        "Analyze my stats",
        "Explain triggers & conjugates",
        "App status & backup",
    )

    override suspend fun respond(
        prompt: String,
        context: AssistantContextSnapshot,
    ): AssistantReply {
        val q = prompt.trim().lowercase()
        return when {
            q.isBlank() -> AssistantReply(
                text = "Ask me about cube notation, your current ${context.eventLabel} scramble, real session stats, WCA inspection rules, CFOP/Roux practice ideas, or SWIFT CUBE troubleshooting. Note: I am running in Offline Help Mode with no cloud AI model connected.",
            )

            q.contains("invalid") || q.contains("parity") || q.contains("twist") || q.contains("flip") ||
                q.contains("impossible") || q.contains("validat") || q.contains("can't solve") || q.contains("cannot solve") ->
                solverValidationReply(context)

            (context.methodBookInChallenge || context.trainingInChallenge) && (
                q.contains("answer") || q.contains("give me") || q.contains("tell me") ||
                    q.contains("cheat") || q.contains("solve challenge") || q.contains("solve this") ||
                    q.contains("solution") || q.contains("algorithm") || q.contains("moves")
                ) ->
                challengeAntiSpoilerCoachReply(context)

            q.contains("train") || q.contains("weak") || q.contains("consistency") || q.contains("fingertrick") ||
                q.contains("execution") || q.contains("drill") ->
                trainingCoachReply(context, q)

            q.contains("method book") || q.contains("coach") || q.contains("lesson") || q.contains("review") ||
                q.contains("mastery") || q.contains("trigger") || q.contains("conjugate") || q.contains("sune") ||
                q.contains("petrus") || q.contains("zz") || q.contains("ortega") || q.contains("eoline") ->
                methodBookCoachReply(context, q)

            q.contains("solver") || q.contains("camera") || q.contains("scan") || q.contains("step-by-step") ||
                q.contains("solution") || q.contains("solve my") || q.contains("solve cube") || q.contains("explain solver") ->
                solverHelpReply(context)

            q.contains("scramble") || q.contains("break down") || q.contains("breakdown") ->
                scrambleBreakdownReply(context)

            q.contains("cube state") || q.contains("my cube") || (q.contains("undo") && q.contains("cube")) ||
                (q.contains("history") && q.contains("cube")) ->
                cubeStateReply(context)

            Regex("\\bstats?\\b").containsMatchIn(q) || q.contains("average") || q.contains("ao5") || q.contains("ao12") ||
                q.contains("best") || q.contains("pb") || q.contains("my time") || q.contains("progress") ->
                statsAnalysisReply(context)

            q.contains("notation") || q.contains("move") || q.contains("prime") || q.contains("slice") || q.contains("wide") ->
                notationReply()

            q.contains("inspect") || q.contains("+2") || q.contains("dnf") || q.contains("penalty") || q.contains("wca") || q.contains("rule") ->
                inspectionRulesReply()

            q.contains("practice") || q.contains("plan") || q.contains("improve") || q.contains("faster") ||
                q.contains("cfop") || q.contains("roux") || q.contains("beginner") ->
                practicePlanReply(context)

            q.contains("theme") || q.contains("color") || q.contains("font") || q.contains("background") || q.contains("custom") ->
                AssistantReply(
                    text = "You can customize both the Timer and the whole app:\n" +
                        "• Timer Customization edits timer background, digits font, alignment, scramble position, and timer presets.\n" +
                        "• Global Theme Editor edits app-wide colors, surfaces, borders, corner radius, typography, reduced motion, and assistant display settings.",
                    actions = listOf(
                        AssistantAction("Open Theme Editor", PlatformModules.ROUTE_THEME_EDITOR),
                        AssistantAction("Timer Customization", PlatformModules.ROUTE_TIMER_CUSTOMIZE),
                    ),
                )

            (q.contains("backup") || q.contains("export") || q.contains("import") || q.contains("data") || q.contains("loss")) &&
                !q.contains("status") && !q.contains("version") ->
                AssistantReply(
                    text = "Your solves and sessions are saved locally on this device in Room. To back them up, open Timer Settings and export a JSON backup (swift_cube_backup_v1). Sign in from Settings to enable cloud sync with Cloud Firestore.",
                    actions = listOf(
                        AssistantAction("Open Timer Settings", PlatformModules.ROUTE_TIMER_SETTINGS),
                    ),
                )

            q.contains("auth") || q.contains("sign in") || q.contains("login") || q.contains("google") ||
                q.contains("password") || q.contains("account") || q.contains("cloud") ->
                AssistantReply(
                    text = if (context.authConfigured) {
                        "Online authentication is configured in this build. You can manage your account from Settings."
                    } else {
                        "Online authentication, Google Sign-In, activation links, and password reset delivery are NOT connected yet in this build (${context.displayVersion}). All timing, scrambles, stats, and themes work locally on your device."
                    },
                    actions = listOf(
                        AssistantAction("Open Settings", PlatformModules.ROUTE_SETTINGS),
                    ),
                )

            q.contains("f2l") || q.contains("oll") || q.contains("pll") || q.contains("cross") || q.contains("layer") ->
                beginnerConceptsReply(context)

            q.contains("algorithm") || q.contains("algo") || q.contains("reverse") ->
                algorithmHelpReply(context)

            q.contains("playground") || q.contains("3d") || q.contains("orbit") || q.contains("gesture") ->
                playgroundHelpReply(context)

            q.contains("trouble") || q.contains("bug") || q.contains("error") || q.contains("version") || q.contains("status") ->
                AssistantReply(
                    text = "Build status (${context.displayVersion}):\n" +
                        "• Scramble engine: Official TNoodle (13 WCA events).\n" +
                        "• Interactive 3D Playground & Rendering (Phase 3 + Phase 6): Active for 2×2 through 7×7 cubes with precomputed static geometry, zero-allocation frame buffers, draw-phase camera updates, Orbit/Turn separation, scramble playback, algorithm workspace, move history, and cube appearance customization.\n" +
                        "• Cube Solver (Phase 4): Active for 2×2 (optimal BFS <= 11 HTM) and 3×3 (Kociemba Two-Phase), with strict mathematical validation, mandatory move-verification, manual sticker editor, CameraX guided 6-face scanner, step-by-step playback, and saved history.\n" +
                        "• Interactive Method Book (Phase 5): Active with 4-stage learning, verified Algorithm Library, Daily Challenges, Skill Achievements, and evidence-gated Mastery tracking (${context.methodBookMasteredCount}/${context.methodBookTotalLessons.coerceAtLeast(1)} mastered).\n" +
                        "• Training & Performance Lab (Phase 6): Active with Training Dashboard, optimal Cross Trainer (<= 8 HTM BFS), F2L/OLL/PLL Recognition & Practice Trainers, Algorithm Execution Timing Lab, Inspection & Planning Trainer (isolated from Timer DB), personalized adaptive training plans, and Statistics & Progress tracking (${context.trainingTotalSessions} drills logged, today ${context.trainingTodaySessions}/${context.trainingDailyGoal}).\n" +
                        "• Local storage: Room DB for Timer solves/sessions, DataStore for theme, playground, solver, method book, training & assistant history.\n" +
                        "• Cloud & AI: Firebase Authentication (Google Sign-In), Cloud Firestore sync, and Firebase AI Logic Gemini assistant with automatic offline fallback.",
                    actions = listOf(
                        AssistantAction("Open Training Lab", PlatformModules.ROUTE_TRAINING),
                        AssistantAction("Open Method Book", PlatformModules.ROUTE_METHOD_BOOK),
                        AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND),
                    ),
                )

            q.contains("timer") || q.contains("hold") || q.contains("undo") || q.contains("shortcut") || q.contains("keyboard") ->
                AssistantReply(
                    text = "Timer controls:\n" +
                        "• Tap once to begin WCA inspection (if enabled).\n" +
                        "• Hold until digits turn green, release to start.\n" +
                        "• Tap anywhere (or press Space) to stop.\n" +
                        "• Use the bottom bar to step Back/Next scramble, apply OK/+2/DNF, Undo, or Delete the last solve.\n" +
                        "• Keyboard shortcuts: Space (timer), N (new scramble), 2 (+2), D (DNF), Esc (cancel).",
                    actions = listOf(
                        AssistantAction("Open Timer", PlatformModules.ROUTE_TIMER),
                        AssistantAction("Timer Settings", PlatformModules.ROUTE_TIMER_SETTINGS),
                    ),
                )

            else -> AssistantReply(
                text = "I am running in Offline Help Mode (no cloud AI model connected), so I answer using built-in speedcubing guides and your real local app data. Try asking about:\n" +
                    "• \"Break down my scramble\"\n" +
                    "• \"Analyze my stats\"\n" +
                    "• \"Explain cube notation\"\n" +
                    "• \"WCA inspection rules\"\n" +
                    "• \"Practice plan\"\n" +
                    "• \"App status & backup\"",
                actions = listOf(
                    AssistantAction("Open Timer", PlatformModules.ROUTE_TIMER),
                    AssistantAction("Open Statistics", PlatformModules.ROUTE_TIMER_STATS),
                ),
            )
        }
    }

    private fun scrambleBreakdownReply(ctx: AssistantContextSnapshot): AssistantReply {
        val raw = ctx.currentScramble.trim()
        if (raw.isEmpty()) {
            return AssistantReply(
                text = "There is no active ${ctx.eventLabel} scramble loaded right now. Open the Timer screen to generate an official TNoodle scramble first.",
                actions = listOf(AssistantAction("Open Timer", PlatformModules.ROUTE_TIMER)),
            )
        }
        val tokens = raw.split(Regex("\\s+")).filter { it.isNotBlank() }
        val preview = tokens.take(6).joinToString(" ") { explainShortToken(it) }
        return AssistantReply(
            text = "Current ${ctx.eventLabel} scramble (${tokens.size} moves):\n$raw\n\n" +
                "First moves decoded:\n$preview\n\n" +
                "Hold the puzzle with white on top (U) and green in front (F) before applying a standard WCA cube scramble. Use the 3-line Timer Menu to inspect the 2D net or 3D preview (for 2×2–7×7 cubes).",
            actions = listOf(AssistantAction("Open Timer", PlatformModules.ROUTE_TIMER)),
        )
    }

    private fun statsAnalysisReply(ctx: AssistantContextSnapshot): AssistantReply {
        if (ctx.totalSolves == 0) {
            return AssistantReply(
                text = "No solves are recorded yet in ${ctx.eventLabel} · ${ctx.sessionName}. I won't make up sample averages — complete at least 1 solve for a best single, 5 for Ao5, and 12 for Ao12.",
                actions = listOf(AssistantAction("Start Timing", PlatformModules.ROUTE_TIMER)),
            )
        }
        val lines = buildList {
            add("Real recorded stats for ${ctx.eventLabel} · ${ctx.sessionName}:")
            add("• Total solves: ${ctx.totalSolves}")
            add("• Best single: ${ctx.bestSingleFormatted ?: "—"}")
            add("• Current Ao5: ${ctx.ao5Formatted ?: "Need ${5 - ctx.totalSolves} more"}")
            add("• Current Ao12: ${ctx.ao12Formatted ?: "Need ${12 - ctx.totalSolves} more"}")
            if (ctx.meanFormatted != null) add("• Session mean: ${ctx.meanFormatted}")
            add("• Penalties: ${ctx.plusTwoCount} (+2), ${ctx.dnfCount} (DNF)")
        }
        val tip = when {
            ctx.dnfCount > 0 && ctx.dnfCount * 5 >= ctx.totalSolves ->
                "\n\nObservation: Over 20% of solves are DNF. Consider practicing slower inspection and clean stopping before pushing TPS."
            ctx.totalSolves >= 5 && ctx.ao5Formatted != null ->
                "\n\nObservation: You have a valid trimmed Ao5. Open Statistics to review your solve-time chart and consistency."
            else -> ""
        }
        return AssistantReply(
            text = lines.joinToString("\n") + tip,
            actions = listOf(
                AssistantAction("Open Statistics", PlatformModules.ROUTE_TIMER_STATS),
                AssistantAction("Open History", PlatformModules.ROUTE_TIMER_HISTORY),
            ),
        )
    }

    private fun notationReply(): AssistantReply = AssistantReply(
        text = "Standard WCA Cube Notation:\n" +
            "• Faces: U (Up), D (Down), R (Right), L (Left), F (Front), B (Back).\n" +
            "• Plain letter (R) = 90° clockwise looking at that face.\n" +
            "• Prime (R') = 90° counter-clockwise.\n" +
            "• Double (R2) = 180° turn.\n" +
            "• Wide turns (Rw / r / 3Uw) = turn outer + inner layer(s) together.\n" +
            "• Slices: M (follows L), E (follows D), S (follows F).\n" +
            "• Whole-cube rotations: x (follows R), y (follows U), z (follows F).",
        actions = listOf(AssistantAction("Open Timer", PlatformModules.ROUTE_TIMER)),
    )

    private fun inspectionRulesReply(): AssistantReply = AssistantReply(
        text = "WCA Inspection Rules (summary):\n" +
            "• Up to 15 seconds to inspect before starting the timer.\n" +
            "• Audio alerts trigger at 8s and 12s (if enabled in Timer Settings).\n" +
            "• Starting between 15.00s and 17.00s adds a +2 penalty automatically.\n" +
            "• Exceeding 17.00s results in a DNF.\n" +
            "• You can disable or adjust inspection duration in Timer Settings.",
        actions = listOf(AssistantAction("Open Timer Settings", PlatformModules.ROUTE_TIMER_SETTINGS)),
    )

    private fun practicePlanReply(ctx: AssistantContextSnapshot): AssistantReply {
        val header = if (ctx.totalSolves > 0) {
            "Focused ${ctx.preferredMethod} practice plan (based on ${ctx.totalSolves} recorded solves in ${ctx.eventLabel}):"
        } else {
            "Starter ${ctx.preferredMethod} practice plan (record solves in the Timer to track real progress):"
        }
        val body = when (ctx.preferredMethod.uppercase()) {
            "ROUX" -> "1. First Block planning during 15s inspection (5 untimed solves).\n" +
                "2. Second Block pair tracking without pausing (10 solves).\n" +
                "3. 2-look CMLL recognition drills.\n" +
                "4. LSE (EOLR / M-slice flow) repetition."
            "BEGINNER" -> "1. Cross planning in inspection (white on bottom).\n" +
                "2. First two layers steadily without rushing.\n" +
                "3. Smooth last-layer algorithm recognition.\n" +
                "4. Complete 5–12 timed solves to establish your baseline Ao5/Ao12."
            else -> "1. Cross planning: solve the cross blind during inspection (5 solves).\n" +
                "2. Slow F2L lookahead: turn at 60–70% speed with zero pauses.\n" +
                "3. 2-look OLL/PLL recognition drill (check accuracy before speed).\n" +
                "4. Finish with one timed Ao12 and review penalties."
        }
        return AssistantReply(
            text = "$header\n$body",
            actions = listOf(
                AssistantAction("Open Timer", PlatformModules.ROUTE_TIMER),
                AssistantAction("Open Statistics", PlatformModules.ROUTE_TIMER_STATS),
            ),
        )
    }

    private fun playgroundHelpReply(ctx: AssistantContextSnapshot): AssistantReply {
        val stateLine = if (ctx.playgroundCubeSize != null) {
            val status = if (ctx.playgroundIsSolved == true) "solved" else "unsolved"
            "Current Playground cube: ${ctx.playgroundCubeSize}×${ctx.playgroundCubeSize} ($status, ${ctx.playgroundMoveCount} moves)."
        } else {
            "Open the 3D Playground to explore 2×2 through 7×7 cubes interactively."
        }
        return AssistantReply(
            text = "3D Playground controls:\n" +
                "• Orbit mode: Drag anywhere to rotate around all 6 faces; pinch or use −/+ to zoom.\n" +
                "• Turn mode: Drag across a facelet to turn that layer. Dragging empty space still orbits safely.\n" +
                "• Use the 4 tabs below the cube: Moves (outer, wide, slice, rotations), Scramble (real Timer scramble playback), Algorithms (validate, reverse, save, replay), and History (undo, redo, jump to any state).\n" +
                "• Appearance: Customize all 6 face colors, body color, sticker style, lighting, shadow, background photo, and presets.\n\n$stateLine",
            actions = listOf(
                AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND),
                AssistantAction("Cube Appearance", PlatformModules.ROUTE_PLAYGROUND_APPEARANCE),
            ),
        )
    }

    private fun cubeStateReply(ctx: AssistantContextSnapshot): AssistantReply {
        val size = ctx.playgroundCubeSize
            ?: return AssistantReply(
                text = "No Playground cube session is active in this view yet. Open 3D Playground to load a cube; I never invent cube states.",
                actions = listOf(AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND)),
            )
        val solvedStr = if (ctx.playgroundIsSolved == true) "Solved" else "Unsolved"
        val lines = buildList {
            add("Real 3D Playground state (Offline Help Mode):")
            add("• Cube size: ${size}×${size}")
            add("• Status: $solvedStr")
            add("• Moves applied: ${ctx.playgroundMoveCount}")
            if (!ctx.playgroundLastMove.isNullOrBlank()) add("• Last move: ${ctx.playgroundLastMove}")
            if (ctx.playgroundLoadedScramble.isNotBlank()) add("• Loaded scramble: ${ctx.playgroundLoadedScramble}")
            if (ctx.playgroundAlgorithm.isNotBlank()) add("• Active algorithm text: ${ctx.playgroundAlgorithm}")
        }
        return AssistantReply(
            text = lines.joinToString("\n"),
            actions = listOf(AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND)),
        )
    }

    private fun algorithmHelpReply(ctx: AssistantContextSnapshot): AssistantReply {
        val size = ctx.playgroundCubeSize ?: 3
        val algo = ctx.playgroundAlgorithm.trim()
        if (algo.isEmpty()) {
            return AssistantReply(
                text = "There is no algorithm typed in the Playground workspace yet. Open 3D Playground → Algorithms to enter notation (like R U R' U'), validate every token, reverse it, play step-by-step, or save favorites locally.",
                actions = listOf(AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND)),
            )
        }
        return when (val parsed = CubeState.parseMoveSequence(algo, size)) {
            is MoveParseResult.Valid -> {
                val preview = parsed.moves.take(8).joinToString("\n") { "• ${it.explain()}" }
                val inverse = parsed.moves.asReversed().joinToString(" ") { it.inverse().raw }
                val moreNote = if (parsed.moves.size > 8) "\n(Showing first 8 of ${parsed.moves.size} moves.)" else ""
                AssistantReply(
                    text = "Active ${size}×${size} algorithm (${parsed.moves.size} valid moves):\n$algo\n\n$preview$moreNote\n\nInverse / reverse:\n$inverse",
                    actions = listOf(AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND)),
                )
            }
            is MoveParseResult.Invalid -> AssistantReply(
                text = "Your current ${size}×${size} algorithm text has notation errors:\n${parsed.summary}",
                actions = listOf(AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND)),
            )
        }
    }

    private fun solverHelpReply(ctx: AssistantContextSnapshot): AssistantReply {
        val liveSummary = if (ctx.solverCubeSize != null) {
            buildString {
                append("\n\nCurrent Solver workspace (${ctx.solverCubeSize}×${ctx.solverCubeSize}):")
                append("\n• Validation: ${if (ctx.solverIsValid == true) "Valid" else ctx.solverValidationSummary ?: "Not validated yet"}")
                if (ctx.solverMoveCount > 0) {
                    append("\n• Verified solution (${ctx.solverMoveCount} moves): ${ctx.solverNotation}")
                    append("\n• Playback progress: Step ${ctx.solverCurrentStep} of ${ctx.solverMoveCount}")
                    ctx.solverCurrentMoveText?.let { append(" ($it)") }
                } else {
                    append("\n• No active solution computed yet. Tap Solve on a valid 2×2 or 3×3 state.")
                }
            }
        } else ""

        return AssistantReply(
            text = "Cube Solver guide (Offline Help Mode):\n" +
                "• Supported puzzles: 2×2 (optimal BFS <= 11 moves) and 3×3 (Kociemba two-phase). Every solution is re-run on a fresh copy and checked to be 100% solved before displaying.\n" +
                "• Input methods: Paint stickers manually, import your active 3D Playground cube or Timer scramble, or use the CameraX guided 6-face scanner (F -> R -> B -> L -> U -> D).\n" +
                "• Camera tips: Avoid glare on glossy stickers and tap any '?' uncertain cell to adjust before confirming the face.\n" +
                "• Step-by-step playback: Switch between Beginner Tips and Concise Notation while stepping Prev/Next or auto-playing.$liveSummary",
            actions = listOf(
                AssistantAction("Open Cube Solver", PlatformModules.ROUTE_SOLVER),
                AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND),
            ),
        )
    }

    private fun solverValidationReply(ctx: AssistantContextSnapshot): AssistantReply {
        val currentIssue = if (ctx.solverIsValid == false && !ctx.solverValidationSummary.isNullOrBlank()) {
            "Current Solver issue (${ctx.solverCubeSize ?: 3}×${ctx.solverCubeSize ?: 3}): ${ctx.solverValidationSummary}\n\n"
        } else ""

        return AssistantReply(
            text = "${currentIssue}Why a painted or scanned cube can be rejected (no fake solutions):\n" +
                "• Wrong sticker counts: Each of the 6 colors must appear exactly 4 times (2×2) or 9 times (3×3).\n" +
                "• Invalid centers (3×3): All 6 centers must be different colors, and opposite centers must pair (White/Yellow, Green/Blue, Red/Orange).\n" +
                "• Duplicate or impossible pieces: Every corner has 3 distinct non-opposite colors; every edge has 2 distinct non-opposite colors.\n" +
                "• Corner twist / edge flip / parity: A physical cube only moves by face turns, so a single twisted corner, flipped edge, or swapped pair of two pieces cannot be solved without physically disassembling the cube.",
            actions = listOf(
                AssistantAction("Fix in Cube Solver", PlatformModules.ROUTE_SOLVER),
            ),
        )
    }

    private fun beginnerConceptsReply(ctx: AssistantContextSnapshot): AssistantReply = AssistantReply(
        text = "Core speedcubing stages (${ctx.preferredMethod} / 3×3 overview):\n" +
            "• Cross: Solve the 4 bottom-layer edges matching both the bottom center and side centers.\n" +
            "• F2L (First Two Layers): Pair each bottom corner with its matching middle-layer edge and insert them together.\n" +
            "• OLL (Orientation of the Last Layer): Make the entire top face one solid color (2-Look OLL uses Edges first, then Corners).\n" +
            "• PLL (Permutation of the Last Layer): Cycle the last-layer corners and edges into their solved positions without breaking the top color.\n\n" +
            "Tip: In Cube Solver's Solution tab, switch explanation mode to Beginner for plain-English move guidance.",
        actions = listOf(
            AssistantAction("Open Cube Solver", PlatformModules.ROUTE_SOLVER),
            AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND),
        ),
    )

    private fun challengeAntiSpoilerCoachReply(ctx: AssistantContextSnapshot): AssistantReply {
        val isTrainingChallenge = ctx.trainingInChallenge && !ctx.methodBookInChallenge
        val challengeName = if (isTrainingChallenge) {
            ctx.trainingActiveTab ?: "this Independent Training Drill"
        } else {
            ctx.methodBookCurrentLessonTitle ?: "this Independent Challenge"
        }
        val detailLabel = if (isTrainingChallenge) {
            "Independent Drill"
        } else {
            ctx.methodBookChallengeObjective ?: "the active variant"
        }
        val returnRoute = if (isTrainingChallenge) PlatformModules.ROUTE_TRAINING else PlatformModules.ROUTE_METHOD_BOOK
        val returnLabel = if (isTrainingChallenge) "Return to Training Lab" else "Return to Challenge"
        return AssistantReply(
            text = "Independent Challenge Coaching (Zero Spoiler Policy):\n" +
                "I will NOT reveal the exact move sequence for $challengeName ($detailLabel), because mastery comes from spotting the pattern yourself.\n\n" +
                "Ask yourself these guiding questions instead:\n" +
                "1. Which fixed centers define the target positions for your pieces?\n" +
                "2. Does the top layer need an alignment (AUF) turn before opening the working column?\n" +
                "3. Whenever you open a solved lower layer (like R or F), which inverse turn closes it safely afterward?",
            actions = listOf(
                AssistantAction(returnLabel, returnRoute),
            ),
        )
    }

    private fun methodBookCoachReply(ctx: AssistantContextSnapshot, query: String): AssistantReply {
        val progressSummary = if (ctx.methodBookTotalLessons > 0) {
            "Progress: ${ctx.methodBookMasteredCount}/${ctx.methodBookTotalLessons} lessons mastered."
        } else {
            "Open Method Book to explore Beginner LBL, CFOP, Roux, ZZ, Petrus, and Ortega (2×2)."
        }

        val reviewLine = if (!ctx.methodBookNeedsReviewTitle.isNullOrBlank()) {
            "\nRecommended next review: \"${ctx.methodBookNeedsReviewTitle}\" — try solving a fresh Stage C variant and checking why each move returns your lower layers intact."
        } else {
            ""
        }

        val conceptBlock = when {
            query.contains("trigger") || query.contains("conjugate") || query.contains("sune") ->
                "How triggers & conjugates work:\n" +
                    "• Bracket triggers like R U R' U' lift a slot up, swap what is inside U, and close R' down so solved lower layers survive.\n" +
                    "• Wrapping a trigger inside X ... X' (a conjugate, like F (R U R' U') F') tilts pieces temporarily into position without permanently breaking F2L.\n" +
                    "• Sune (R U R' U R U2 R') simply lifts the FR F2L pair out, pushes it away, and sweeps it back home via U2."
            query.contains("zz") || query.contains("eoline") ->
                "ZZ Edge Orientation intuition:\n" +
                    "• Turning R, U, L, or D NEVER flips an edge between GOOD and BAD—only 90° turns on F or B flip 4 edges at once.\n" +
                    "• Gather 4 bad edges onto F (or B), turn once, and finish F2L rotationlessly!"
            query.contains("petrus") ->
                "Petrus blockbuilding intuition:\n" +
                    "• Grow a compact 2×2×2 corner-edge anchor first, expand to 2×2×3, orient remaining bad edges mid-solve, then finish F2L cleanly with <R, U>."
            query.contains("ortega") ->
                "Ortega (2×2) intuition:\n" +
                    "• Make any solid first face without worrying about side bar matching, orient the opposite face with 2×2 OLL triggers, then swap both layers together in PBL (R2 U' B2 U2 R2 U' R2 or R2 F2 R2)."
            query.contains("review") ->
                "Mastery & Review Coaching:\n" +
                    "• Watching Stage A alone only marks a lesson 'Learning'. True 'Mastered' status requires Guided Execution + 2+ varied Stage C Independent solves + 100% on the Understanding Check."
            else -> {
                val activeLessonInfo = if (!ctx.methodBookCurrentLessonTitle.isNullOrBlank()) {
                    "Currently open: ${ctx.methodBookCurrentLessonTitle} (${ctx.methodBookCurrentStage ?: "Method Book"})."
                } else {
                    "Follow the 4-stage loop: Stage A (Watch & Understand) -> Stage B (Guided Practice) -> Stage C (Independent Challenge on varied states) -> Stage D (Understanding Check)."
                }
                "$activeLessonInfo\nTip: Practice recognizing piece pairs by centers & headlights rather than memorizing isolated letters."
            }
        }

        return AssistantReply(
            text = "$conceptBlock\n\n$progressSummary$reviewLine",
            actions = listOf(
                AssistantAction("Open Method Book", PlatformModules.ROUTE_METHOD_BOOK),
                AssistantAction("Open 3D Playground", PlatformModules.ROUTE_PLAYGROUND),
            ),
        )
    }

    private fun trainingCoachReply(ctx: AssistantContextSnapshot, query: String): AssistantReply {
        val summaryLine = if (ctx.trainingTotalSessions > 0) {
            buildString {
                append("Training Lab summary (Offline Help Mode): ${ctx.trainingTodaySessions} drills today, ${ctx.trainingTotalSessions} total")
                ctx.trainingOverallAccuracyPct?.let { append(", $it% accuracy") }
                ctx.trainingCrossAvgMoves?.let {
                    append(String.format(java.util.Locale.US, ", Cross avg %.1f HTM", it))
                }
                append(".")
            }
        } else {
            "No Training Lab drills are recorded yet—I never fabricate metrics. Start with Cross or F2L in Training Lab to measure real baseline accuracy."
        }
        val weakLine = ctx.trainingWeakAreaTop?.let { "\nPriority focus area from your real history: $it." }.orEmpty()
        val tipBlock = when {
            query.contains("fingertrick") || query.contains("execution") ->
                "Execution & Ergonomic Practice:\n" +
                    "• Keep wrists neutral during <R, U> triggers—flick U/U' with index fingers and avoid full-hand regrips mid-trigger.\n" +
                    "• Run 3–5 consecutive timed rounds in Execution Trainer and watch time spread narrow before chasing raw speed."
            query.contains("cross") ->
                "Cross Efficiency Focus:\n" +
                    "• Solve with White on Down, matching relative side order (Green -> Red -> Blue -> Orange clockwise) before the final D alignment.\n" +
                    "• Aim within +1–2 moves of Cross Trainer's exact optimal reference."
            else ->
                "Structured Training Loop:\n" +
                    "• Cross Trainer: Plan all 4 bottom edges before turning (target <= 8 HTM).\n" +
                    "• F2L & OLL/PLL Recognition: Use Recognition Quiz mode so pattern spotting becomes instant.\n" +
                    "• Inspection Lab: Rehearse 15s countdowns safely (isolated from Timer Room solves)."
        }
        return AssistantReply(
            text = "$summaryLine$weakLine\n\n$tipBlock",
            actions = listOf(
                AssistantAction("Open Training Lab", PlatformModules.ROUTE_TRAINING),
                AssistantAction("Open Method Book", PlatformModules.ROUTE_METHOD_BOOK),
            ),
        )
    }

    private fun explainShortToken(token: String): String {
        val base = token.replace("'", "").replace("2", "")
        val turn = when {
            token.endsWith("2") -> "180°"
            token.endsWith("'") -> "counter-clockwise 90°"
            else -> "clockwise 90°"
        }
        return "$token ($base $turn)"
    }
}
