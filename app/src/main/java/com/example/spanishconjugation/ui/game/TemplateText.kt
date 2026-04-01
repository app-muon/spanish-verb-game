package com.example.spanishconjugation.ui.game

internal const val InlineTemplateBlankFallback = "_______"

private val TemplateBlankRegex = "_+".toRegex()

internal fun splitTemplateAroundBlank(template: String): Pair<String, String> {
    val blankMatch = TemplateBlankRegex.find(template) ?: return template to ""
    val prefix = template.substring(0, blankMatch.range.first).trimEnd()
    val suffix = template.substring(blankMatch.range.last + 1).trimStart()
    return prefix to suffix
}

internal fun fillTemplateWithAnswer(template: String, answer: String): String {
    val blankMatch = TemplateBlankRegex.find(template) ?: return template
    return buildString {
        append(template.substring(0, blankMatch.range.first))
        append(answer)
        append(template.substring(blankMatch.range.last + 1))
    }
}
