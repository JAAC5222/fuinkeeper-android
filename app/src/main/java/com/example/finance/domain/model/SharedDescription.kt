package com.example.finance.domain.model

/**
 * La API de gastos compartidos solo tiene una descripción libre (su categoría guarda el modo),
 * así que la categoría y la referencia viajan como marcas al inicio: "[CAT:Comida][REF:id] comentario".
 */
data class SharedDescription(
    val comment: String,
    val categoryName: String? = null,
    /** Id con el que se etiquetaron los pagos; se conserva si el gasto se vuelve a crear. */
    val ref: String? = null
) {
    fun encode(): String {
        val category = categoryName?.replace("[", "(")?.replace("]", ")")?.trim()
        val marks = buildString {
            if (!category.isNullOrEmpty()) append("[CAT:$category]")
            if (ref != null) append("[REF:$ref]")
        }
        return "$marks ${comment.trim()}".trim()
    }

    companion object {
        private val mark = Regex("^\\s*\\[(CAT|REF|MODE):([^\\]]*)]")

        /** Antes, un gasto sin comentario se subía con el modo como descripción. */
        private val modeOnly = setOf("50_50", "percentages", "0_percent")

        fun parse(description: String): SharedDescription {
            var rest = description
            var category: String? = null
            var ref: String? = null
            while (true) {
                val match = mark.find(rest) ?: break
                val (name, value) = match.destructured
                if (name == "CAT") category = value
                if (name == "REF") ref = value
                rest = rest.substring(match.range.last + 1)
            }
            val comment = rest.trim().takeUnless { it in modeOnly }.orEmpty()
            return SharedDescription(comment, category, ref)
        }
    }
}
