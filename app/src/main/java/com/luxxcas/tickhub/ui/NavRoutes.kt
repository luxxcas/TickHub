package com.luxxcas.tickhub.ui

import com.luxxcas.tickhub.data.Rule
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/**
 * Type-safe destinations for the whole app. Backed by miuix-nav so the stack
 * survives configuration changes / process death and supports predictive back
 * (right-edge swipe) via NavDisplay — no Boolean-driven screen switching.
 */
@Serializable
sealed interface Route : NavKey {
    /** Not signed in: GitHub Device Flow. Root when there is no session. */
    @Serializable
    data object Login : Route

    /** Signed-in shell: single Scaffold + glass bars + horizontal pager. */
    @Serializable
    data object Main : Route

    /** Create a new rule (no existing rule to prefill). */
    @Serializable
    data object RuleEditNew : Route

    /** Edit an existing rule; the rule is serializable and restored with the stack. */
    @Serializable
    data class RuleEdit(val rule: Rule) : Route

    /** Debug log viewer, pushed from Settings. */
    @Serializable
    data object LogViewer : Route

    /** Repo & workflow setup, pushed from the overview quick action or Settings. */
    @Serializable
    data object Repos : Route
}
