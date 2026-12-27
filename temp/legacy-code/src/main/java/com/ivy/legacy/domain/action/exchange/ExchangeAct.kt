package com.ivy.wallet.domain.action.exchange

import arrow.core.Option
import arrow.core.Some
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.frp.action.FPAction
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import java.math.BigDecimal
import javax.inject.Inject

@Suppress("UnusedPrivateProperty")
class ExchangeAct @Inject constructor(
    private val exchangeRatesDao: ExchangeRatesDao,
) : FPAction<ExchangeAct.Input, Option<BigDecimal>>() {
    override suspend fun Input.compose(): suspend () -> Option<BigDecimal> = suspend {
        // Offline single-currency mode: treat all amounts 1:1 without external exchange rates
        Some(amount)
    }

    data class Input(
        val data: ExchangeData,
        val amount: BigDecimal
    )
}

fun actInput(
    data: ExchangeData,
    amount: BigDecimal
): ExchangeAct.Input = ExchangeAct.Input(
    data = data,
    amount = amount
)
