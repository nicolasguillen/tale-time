package com.nicolasguillen.taletime.detekt

import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider

/** The project's own rules, the `tale-time` rule set in detekt/detekt.yml. */
class TaleTimeRuleSetProvider : RuleSetProvider {
    override val ruleSetId = RuleSetId("tale-time")

    override fun instance() = RuleSet(ruleSetId, listOf(::LongFile))
}
