package com.cvgai.app.core.nav

object Routes {
    const val ONBOARDING: String = "onboarding"
    const val WORKBENCH: String = "workbench"
    const val WORKSPACE: String = "workspace"
    const val PROVIDERS: String = "providers"
    const val DEBATE_SETUP: String = "debate_setup"
    const val DEBATE_RUN: String = "debate_run"
    const val REPORT: String = "report"
    const val COMPARE: String = "compare"
    const val SETTINGS: String = "settings"

    val all: List<String> = listOf(
        ONBOARDING, WORKBENCH, WORKSPACE, PROVIDERS,
        DEBATE_SETUP, DEBATE_RUN, REPORT, COMPARE, SETTINGS
    )
}
