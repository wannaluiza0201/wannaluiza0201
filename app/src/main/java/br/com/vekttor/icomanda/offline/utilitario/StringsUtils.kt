package br.com.vekttor.icomanda.offline.utilitario

import java.text.Normalizer

object StringsUtils {
    fun String.normalizado(): String {
        return Normalizer.normalize(this, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
    }
}