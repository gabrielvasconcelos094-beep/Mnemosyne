package app.mnemosyne.ui

import app.mnemosyne.coursepackage.model.CalloutKind
import app.mnemosyne.coursepackage.model.CardRole
import app.mnemosyne.coursepackage.model.QuestionPurpose

/**
 * User-facing labels (pt-BR). Kept in one place so a future move to Android string
 * resources and other languages is mechanical (see ROADMAP).
 */
object Labels {
    fun depth(value: String) = when (value) {
        "ESSENTIAL" -> "Essencial"
        "INTERMEDIATE" -> "Intermediário"
        "ADVANCED" -> "Aprofundado"
        else -> value
    }

    private val categories = mapOf(
        "literature" to "Literatura", "philosophy" to "Filosofia", "linguistics" to "Linguística",
        "history" to "História", "psychology" to "Psicologia", "arts_film" to "Artes e cinema",
        "sciences" to "Ciências", "languages" to "Idiomas", "general" to "Conhecimentos gerais",
    )

    fun category(key: String?): String? = key?.let { categories[it] ?: it }

    val defaultCategories: List<String> get() = categories.values.toList()

    fun role(role: CardRole?) = when (role) {
        CardRole.INTRODUCTION -> "Introdução"
        CardRole.CONCEPT -> "Conceito"
        CardRole.CONTEXT -> "Contexto"
        CardRole.THEORY -> "Exposição"
        CardRole.EXAMPLE -> "Exemplo"
        CardRole.COMPARISON -> "Comparação"
        CardRole.QUOTE -> "Citação"
        CardRole.ILLUSTRATION -> "Ilustração"
        CardRole.APPLICATION -> "Aplicação"
        CardRole.SYNTHESIS -> "Síntese"
        null -> null
    }

    fun purpose(p: QuestionPurpose) = purpose(p.name)

    fun purpose(name: String) = when (name) {
        "RECALL" -> "Recordar"
        "UNDERSTANDING" -> "Compreender"
        "APPLICATION" -> "Aplicar"
        "TRANSFER" -> "Transferir"
        else -> name
    }

    fun purposeExplanation(name: String) = when (name) {
        "RECALL" -> "Recuperar fatos e definições."
        "UNDERSTANDING" -> "Explicar, relacionar e distinguir ideias."
        "APPLICATION" -> "Usar a ideia em situações parecidas com as estudadas."
        "TRANSFER" -> "Usar a ideia em situações novas, diferentes das estudadas."
        else -> ""
    }

    fun callout(kind: CalloutKind) = when (kind) {
        CalloutKind.NOTE -> "Nota"
        CalloutKind.KEY -> "Ponto-chave"
        CalloutKind.EXAMPLE -> "Exemplo"
        CalloutKind.WARNING -> "Atenção"
    }

    fun confidence(level: Int) = when (level) {
        1 -> "Chutando"
        2 -> "Talvez"
        3 -> "Tenho certeza"
        else -> ""
    }

    fun understanding(level: Int) = when (level) {
        1 -> "Pouco"
        2 -> "Em parte"
        3 -> "Bem"
        4 -> "Muito bem"
        else -> ""
    }

    fun minutes(min: Int?): String? = min?.let { if (it < 60) "$it min" else "${it / 60} h ${(it % 60).takeIf { m -> m > 0 }?.let { m -> "$m min" } ?: ""}".trim() }

    /** "1 aula", "3 aulas". */
    fun count(n: Int, singular: String, plural: String) = "$n ${if (n == 1) singular else plural}"

    fun percent(rate: Double?): String = rate?.let { "${Math.round(it * 100)}%" } ?: "—"
}
