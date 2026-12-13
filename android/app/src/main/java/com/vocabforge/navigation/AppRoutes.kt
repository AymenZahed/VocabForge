package com.vocabforge.navigation

object AppRoutes {
    const val REVIEW = "review"
    const val ADD_WORD = "add_word"
    const val WORD_DETAIL = "word/{wordId}"
    const val EDIT_WORD = "edit_word/{wordId}"
    const val EXERCISE = "exercise/{mode}"
    const val HISTORY = "history"

    fun wordDetail(id: Long): String = "word/$id"
    fun editWord(id: Long): String = "edit_word/$id"
    fun exercise(mode: String): String = "exercise/$mode"
}
