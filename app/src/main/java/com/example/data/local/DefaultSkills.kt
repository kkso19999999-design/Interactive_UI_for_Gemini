package com.example.data.local

object DefaultSkills {
    val builtInPresets: List<SkillPreset> = listOf(
        SkillPreset(
            name = "Multi-Canvas Bundle",
            shortChipLabel = "Multi-Canvas",
            category = "Multi-Canvas",
            instructionPrompt = "Whenever helpful, respond with 2 or more separate interactive canvases. Output each canvas inside its own fenced ```html or ```svg code block starting with a comment header: <!-- canvas: Short Title | HTML --> or <!-- canvas: Short Title | SVG -->. Make every HTML canvas completely self-contained with inline CSS/JS and a clean dark-friendly layout.",
            isArmedForAutoAttach = true,
            isBuiltIn = true,
            sortOrder = 1
        ),
        SkillPreset(
            name = "Interactive HTML App",
            shortChipLabel = "HTML App",
            category = "HTML",
            instructionPrompt = "Build the result as a single self-contained ```html document with inline CSS and JavaScript, no external CDN links, responsive mobile-friendly sizing, smooth micro-interactions, and a modern dark studio palette (#0A0D14 background, #EEF2FA text, #4FD1FF accent). Start with <!-- canvas: App Title | HTML -->.",
            isArmedForAutoAttach = false,
            isBuiltIn = true,
            sortOrder = 2
        ),
        SkillPreset(
            name = "Animated SVG Art",
            shortChipLabel = "Anim SVG",
            category = "SVG",
            instructionPrompt = "Create a crisp, scalable animated graphic inside a single ```svg code block with an explicit viewBox, harmonious colors, and smooth CSS @keyframes or SMIL <animate>/<animateTransform> animations. Start with <!-- canvas: Artwork Title | SVG -->.",
            isArmedForAutoAttach = false,
            isBuiltIn = true,
            sortOrder = 3
        ),
        SkillPreset(
            name = "Data Visualizer",
            shortChipLabel = "Data Viz",
            category = "Data Viz",
            instructionPrompt = "Visualize the concepts or numbers as an interactive self-contained ```html dashboard or chart using pure SVG/Canvas and vanilla JavaScript (hover/tap tooltips, filter toggles, animated transitions, zero external libraries). Start with <!-- canvas: Chart Title | HTML -->.",
            isArmedForAutoAttach = false,
            isBuiltIn = true,
            sortOrder = 4
        ),
        SkillPreset(
            name = "Looping Motion Scene",
            shortChipLabel = "Motion",
            category = "Motion",
            instructionPrompt = "Design a seamless looping non-interactive visual animation (either pure ```svg or self-contained ```html with CSS/Canvas) suited for full-screen playback. Focus on elegant timing curves, layered depth, and lighting. Start with <!-- canvas: Scene Title | type -->.",
            isArmedForAutoAttach = false,
            isBuiltIn = true,
            sortOrder = 5
        ),
        SkillPreset(
            name = "UI Prototype",
            shortChipLabel = "UI Mock",
            category = "HTML",
            instructionPrompt = "Create a polished interactive UI prototype inside a single self-contained ```html block using inline CSS and lightweight JS for clickable tabs, toggles, or modals. Keep typography crisp and spacing generous. Start with <!-- canvas: Prototype Name | HTML -->.",
            isArmedForAutoAttach = false,
            isBuiltIn = true,
            sortOrder = 6
        )
    )
}
