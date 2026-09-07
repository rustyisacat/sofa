package com.rusty.sofa.ui.lmstudio

data class LmStudioModelDef(val key: String, val label: String)

/**
 * Hardcoded on both ends, same as Coding Mode's 52 built-in shortcuts: these
 * keys must match entries in the laptop daemon's DEFAULT_SHORTCUTS
 * (companion/sofa_laptop_companion.py). Loading is just a named shortcut
 * under the hood - this list only exists so the LM Studio screen can show a
 * dedicated one-tap-per-model UI with a note underneath each one, instead of
 * these needing to live as generic Coding Mode grid tiles (which have no
 * room for a note).
 */
object LmStudioModels {
    const val UNLOAD_ALL_KEY = "lmstudio_unload_all"

    val ALL = listOf(
        LmStudioModelDef("lmstudio_load_qwen3_4b_2507", "Qwen3 4B (2507)"),
        LmStudioModelDef("lmstudio_load_qwen3_vl_4b", "Qwen3 VL 4B"),
        LmStudioModelDef("lmstudio_load_qwen35_4b_uncensored", "Qwen3.5 4B Uncensored Aggressive"),
        LmStudioModelDef("lmstudio_load_gemma_4_e4b", "Gemma 4 E4B"),
        LmStudioModelDef("lmstudio_load_qwen35_9b", "Qwen3.5 9B"),
        LmStudioModelDef("lmstudio_load_lfm2_700m", "LFM2 700M"),
        LmStudioModelDef("lmstudio_load_lfm2_5_1_2b", "LFM2.5 1.2B"),
    )
}
