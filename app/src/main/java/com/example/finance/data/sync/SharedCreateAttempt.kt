package com.example.finance.data.sync

import com.example.finance.data.remote.ExpenseCreateDto
import com.example.finance.data.remote.ExpensePublicDto
import com.google.gson.Gson

/**
 * Se guarda antes de crear un gasto compartido. Si la respuesta se pierde, permite reconocer
 * el gasto que sí se creó en vez de crearlo otra vez.
 */
data class SharedCreateAttempt(
    val localId: Long,
    val groupId: String,
    val request: ExpenseCreateDto,
    /** Gastos idénticos que ya existían: ninguno es el de este intento. */
    val previousIds: List<String>
) {
    fun encode(): String = Gson().toJson(this)

    fun isResult(expense: ExpensePublicDto): Boolean =
        expense.id !in previousIds && expense.matches(request)

    companion object {
        fun decode(value: String): SharedCreateAttempt = Gson().fromJson(value, SharedCreateAttempt::class.java)
    }
}

fun ExpensePublicDto.matches(request: ExpenseCreateDto): Boolean =
    paid_by_user.id == request.paid_by_id && description == request.description &&
        total_amount == request.total_amount && category == request.category && period == request.period
