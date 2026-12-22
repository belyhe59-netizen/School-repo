package org.bxkr.octodiary.screens.navsections.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.watch.watchRotaryLazyScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.MutableLiveData
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.formatToDay
import org.bxkr.octodiary.formatToLongHumanDateNoTime
import org.bxkr.octodiary.isDemo
import org.bxkr.octodiary.models.daysbalanceinfo.DaysBalanceInfo
import org.bxkr.octodiary.parseFromDayOrNull
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val topUpsLive = MutableLiveData<DaysBalanceInfo?>()
private val isLoadingLive = MutableLiveData(true)
private val walletErrorLive = MutableLiveData<String?>(null)

fun resetWalletState() {
    topUpsLive.postValue(null)
    isLoadingLive.postValue(true)
    walletErrorLive.postValue(null)
}

private fun formatKopeks(kopeks: Long): String {
    return if (kopeks % 100L == 0L) {
        (kopeks / 100L).toString()
    } else {
        String.format(Locale.US, "%.2f", kopeks / 100.0)
    }
}

@Composable
fun Wallet() {
    val hasBalance = DataService.hasMealBalance
    val balance = if (hasBalance) DataService.mealBalance else null
    val isLoading by isLoadingLive.observeAsState(true)
    val topUps by topUpsLive.observeAsState()
    val error by walletErrorLive.observeAsState()
    val clipboardManager = LocalClipboardManager.current
    val isDemo = LocalContext.current.isDemo

    LaunchedEffect(Unit) {
        if (topUps == null && !isDemo) {
            walletErrorLive.value = null
            DataService.getBalanceHistory(
                onError = { err ->
                    walletErrorLive.value = err
                    isLoadingLive.value = false
                }
            ) {
                walletErrorLive.value = null
                topUpsLive.value = it
                isLoadingLive.value = false
            }
        } else if (isDemo) {
            isLoadingLive.value = false
        }
    }

    Box(
        Modifier
            .padding(16.dp, 16.dp, 16.dp)
            .fillMaxWidth()
    ) {
        Column {
            Text(stringResource(R.string.wallet), style = MaterialTheme.typography.titleMedium)
            if (balance != null) {
                NameAndValueText(
                    stringResource(R.string.balance),
                    stringResource(R.string.balance_t, formatKopeks(balance.balance.toLong()))
                )
                NameAndValueText(
                    stringResource(R.string.account_number),
                    balance.clientId.contractId.toString()
                ) {
                    clipboardManager.setText(AnnotatedString(balance.clientId.contractId.toString()))
                }
            }
            if (!error.isNullOrBlank()) {
                Text(
                    error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.size(16.dp))
            val walletListState = rememberLazyListState()
            val walletMetrics = LocalAdaptiveMetrics.current
            LazyColumn(
                state = walletListState,
                modifier = Modifier
                    .then(if (walletMetrics.isWatch) Modifier.watchRotaryLazyScroll(walletListState) else Modifier)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val topUpDays = (topUps?.days ?: emptyList())
                    .filter { it.transactions.any { tx -> tx.type == "TOPUP" } }
                    .distinctBy { it.date }
                items(topUpDays, key = { it.date }) { day ->
                    OutlinedCard(
                        Modifier
                            .fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            NameAndValueText(
                                stringResource(R.string.top_up),
                                day.date.parseFromDayOrNull()?.formatToLongHumanDateNoTime() ?: day.date
                            )
                            day.transactions.forEach { tx ->
                                if (tx.type == "TOPUP") {
                                    Text(
                                        stringResource(
                                            R.string.balance_t,
                                            formatKopeks(tx.sum.toLong())
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                if (topUps?.hasNextPage == true) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton({
                                val lastDay = topUps?.days?.lastOrNull()?.date
                                    ?.parseFromDayOrNull() ?: Date()
                                val dayToRequest = Calendar.getInstance().apply {
                                    time = lastDay
                                    add(Calendar.DAY_OF_YEAR, -1)
                                }.time.formatToDay()
                                isLoadingLive.value = true
                                walletErrorLive.value = null
                                DataService.getBalanceHistory(
                                    fromDay = dayToRequest,
                                    onError = { err ->
                                        walletErrorLive.value = err
                                        isLoadingLive.value = false
                                    }
                                ) {
                                    isLoadingLive.value = false
                                    topUpsLive.value = topUps?.copy(
                                        days = ((topUps?.days ?: emptyList()) + (it.days ?: emptyList()))
                                            .distinctBy { d -> d.date },
                                        hasNextPage = it.hasNextPage
                                    )
                                }
                            }, enabled = !isLoading) {
                                Text(stringResource(R.string.show_more))
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.size(8.dp))
                }
            }
        }
        AnimatedVisibility(
            isLoading,
            Modifier
                .align(Alignment.TopEnd)
                .size(16.dp)
        ) {
            CircularProgressIndicator(strokeWidth = 2.dp)
        }
    }
}