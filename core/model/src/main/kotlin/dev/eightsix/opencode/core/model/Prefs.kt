package dev.eightsix.opencode.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode { System, Light, Dark }

/** Named colour schemes. [Material] follows the dynamic or accent settings; the rest are fixed. */
@Serializable
enum class ThemePalette { Material, Gruvbox, Dracula, Nord, Solarized, TokyoNight, Catppuccin, OneDark, RosePine, Monokai }

@Serializable
enum class ColorSourceKind { Dynamic, Brand, Seed }

@Serializable
enum class ContrastLevel { Standard, Medium, High }

/** How tight lists and rows are across the app (08 §2). */
@Serializable
enum class UiDensity { Compact, Comfortable, Spacious }

@Serializable
enum class MotionPreference { Expressive, Standard, Reduced }

@Serializable
enum class ReasoningMode { Collapsed, Expanded, Hidden }

@Serializable
enum class ToolRowMode { Compact, Detailed }

/** Where a tool call's details open: under its row, or in a bottom sheet. */
@Serializable
enum class ToolDetail { Inline, Sheet }

/** How reasoning shows: open and standalone (default), collapsed and standalone, or folded into the tool group. */
@Serializable
enum class ThinkingMode { Expanded, Collapsed, Grouped }

@Serializable
enum class BackgroundSync { Off, WhileRunning, Always }

@Serializable
enum class Delivery(
    val wire: String,
) {
    Steer("steer"),
    Queue("queue"),
}

/** Local, per-device preferences (08 §2, §16, §17). Stored as one JSON document in DataStore. */
@Serializable
data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.System,
    val palette: ThemePalette = ThemePalette.Material,
    /** Model keys as server/provider/model; a key whose model part is a star stands for a whole provider. */
    val favoriteModels: Set<String> = emptySet(),
    val hiddenModels: Set<String> = emptySet(),
    /** Explicit variant choices, keyed by server/provider/model; absent means server default. */
    val modelVariants: Map<String, String> = emptyMap(),
    val colorSource: ColorSourceKind = ColorSourceKind.Dynamic,
    val seedColor: Int = 0xFF4F46E5.toInt(),
    val contrast: ContrastLevel = ContrastLevel.Standard,
    val followSystemContrast: Boolean = true,
    val pureBlack: Boolean = false,
    val motion: MotionPreference = MotionPreference.Expressive,
    val density: UiDensity = UiDensity.Comfortable,
    /** Transcript text scale in percent (85–130). */
    val transcriptTextPercent: Int = 100,
    val codeFontSp: Int = 13,
    val showReasoning: ReasoningMode = ReasoningMode.Collapsed,
    val toolRows: ToolRowMode = ToolRowMode.Compact,
    val toolDetail: ToolDetail = ToolDetail.Inline,
    /** Show "Default" when the model runs at its default reasoning effort. */
    val showDefaultEffort: Boolean = false,
    /** Fold a run of consecutive tool calls into one expandable row. */
    val groupTools: Boolean = true,
    val thinking: ThinkingMode = ThinkingMode.Expanded,
    val showFooters: Boolean = true,
    /** Wide Markdown tables scroll sideways instead of squeezing their columns. */
    val scrollWideTables: Boolean = true,
    val enterToSend: Boolean = false,
    val busyDelivery: Delivery = Delivery.Steer,
    val confirmStop: Boolean = false,
    val keepScreenOn: Boolean = true,
    val haptics: Boolean = true,
    val openLinksInApp: Boolean = true,
    val backgroundSync: BackgroundSync = BackgroundSync.WhileRunning,
    val hideInRecents: Boolean = false,
    /** Require the device PIN, pattern, password or biometrics whenever the app opens or resumes. */
    val appLock: Boolean = false,
    val experimentalEnabled: Boolean = false,
    val experimentalFeatures: Set<String> = emptySet(),
    val notifyFinished: Boolean = true,
    val notifyNeedsYou: Boolean = true,
    val notifyErrors: Boolean = true,
    val onboardingDone: Boolean = false,
    val autoUpdateCheck: Boolean = true,
)

/** Per-server local preferences. */
@Serializable
data class ServerPrefs(
    val pinnedSessionIds: List<String> = emptyList(),
    val lastProjectId: String? = null,
    val lastSessionId: String? = null,
    val favoriteModels: Set<String> = emptySet(),
    val hiddenModels: Set<String> = emptySet(),
    val recentSearches: List<String> = emptyList(),
    val defaultAgent: String? = null,
    val defaultModel: ModelRef? = null,
    /** Optional opencode-mem plugin web API URL and Basic-auth username (secret stays in the secret store). */
    val memoryBaseUrl: String? = null,
    val memoryUsername: String = "",
)

@Serializable
data class ServersState(
    val profiles: List<ServerProfile> = emptyList(),
    val activeServerId: String? = null,
    val prefs: Map<String, ServerPrefs> = emptyMap(),
)
