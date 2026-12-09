package com.invatech.pockit.ui.friends

/*
 * Friends area combining the personal ledger and connected-friend views.
 * Coordinates QR/manual connection, expense forms, search and friend-detail navigation.
 */

import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.ui.common.ads.PockitBannerAd
import com.invatech.pockit.ui.common.ads.PockitNativeAdCard
import com.invatech.pockit.ui.common.motion.M3NavMotion
import com.invatech.pockit.ui.friends.components.FriendItemCard
import com.invatech.pockit.ui.friends.components.FriendsExpressiveTabLayout
import com.invatech.pockit.ui.friends.components.FriendsSummaryCards
import com.invatech.pockit.ui.friends.components.FriendsTabType
import com.invatech.pockit.ui.friends.components.MyQrCodeSheet
import com.invatech.pockit.ui.friends.components.ScanFriendQrSheet
import com.invatech.pockit.ui.friends.model.ExpenseDirection
import com.invatech.pockit.ui.friends.model.FriendWithBalance
import com.invatech.pockit.ui.home.components.RecordDoodleBackdrop
import com.invatech.pockit.ui.theme.CloudDeep
import com.invatech.pockit.ui.theme.Ink
import com.invatech.pockit.ui.theme.InkMuted
import com.invatech.pockit.ui.theme.Mint
import kotlinx.coroutines.CancellationException

@Composable
fun FriendsScreen(
    modifier: Modifier = Modifier,
    friendsVm: FriendsViewModel = viewModel(),
    onBack: (() -> Unit)? = null
) {
    val accountAsk = com.invatech.pockit.ui.accounts.rememberAccountAsk()
    val financeVm: com.invatech.pockit.ui.finance.FinanceViewModel = viewModel()
    val personalRecords by financeVm.ledger.collectAsState()
    val connectedFriends by friendsVm.friendsWithBalances.collectAsState()
    val personalGroups = remember(personalRecords) { personalRecords.groupBy { it.name } }
    val personalBalances = remember(personalGroups) {
        personalGroups.mapValues { com.invatech.pockit.ui.finance.udharBalance(it.value) }
    }
    var showAddOptions by rememberSaveable { mutableStateOf(false) }
    var showMyQr by rememberSaveable { mutableStateOf(false) }
    var showScanQr by rememberSaveable { mutableStateOf(false) }
    var showPersonalEntry by rememberSaveable { mutableStateOf(false) }
    var selectedPersonalName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedConnectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var showConnectedExpense by rememberSaveable { mutableStateOf(false) }
    var expenseDirection by rememberSaveable { mutableStateOf(ExpenseDirection.GAVE_UDHAR) }
    val motionOn by com.invatech.pockit.ui.common.motion.MotionSettings.enabled.collectAsState()

    val selectedConnected = remember(connectedFriends, selectedConnectedId) {
        connectedFriends.find { it.friend.id == selectedConnectedId }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (onBack != null) com.invatech.pockit.ui.common.design.PockitAppBar(
                title = "Friends",
                subtitle = "Udhar and shared balances",
                onBack = onBack
            )
            Box(Modifier.weight(1f)) {
                UnifiedFriendsOverview(
                    personalBalances = personalBalances,
                    connectedFriends = connectedFriends,
                    onPersonalClick = { selectedPersonalName = it },
                    onConnectedClick = { selectedConnectedId = it },
                    onAddFriend = { showAddOptions = true }
                )
            }
        }

        AnimatedVisibility(
            visible = selectedPersonalName != null,
            enter = slideInHorizontally(initialOffsetX = { it / 3 }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it / 3 }) + fadeOut()
        ) {
            val name = selectedPersonalName
            if (name != null) PersonalFriendDetailScreen(
                name = name,
                records = personalGroups[name].orEmpty(),
                balance = personalBalances[name] ?: 0L,
                busy = financeVm.busy.collectAsState().value,
                onDismiss = { selectedPersonalName = null },
                onAddEntry = { showPersonalEntry = true },
                onDelete = financeVm::deleteEntry
            )
        }

        AnimatedVisibility(
            visible = selectedConnected != null,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
        ) {
            selectedConnected?.let { detail ->
                FriendDetailScreen(
                    friendWithBalance = detail,
                    currentUserId = friendsVm.myUserId,
                    onDismiss = { selectedConnectedId = null },
                    onAddExpense = { direction ->
                        expenseDirection = direction
                        showConnectedExpense = true
                    },
                    onSettleUp = {
                        // Negative balance: you owe them, so money leaves your account.
                        val paying = detail.netBalance < 0
                        accountAsk.ask(if (paying) "Paying ${detail.friend.name}. From which account?" else "${detail.friend.name} is paying you. Into which account?", incoming = !paying) { accountId ->
                            friendsVm.settleBalance(detail.friend.id, accountId)
                        }
                    },
                    onSendReminder = { tone -> friendsVm.sendPaymentReminder(detail.friend.id, detail.netBalance, tone) },
                    onConfirmTransaction = { txId ->
                        val tx = detail.transactions.firstOrNull { it.id == txId }
                        val incoming = when (tx?.direction) {
                            ExpenseDirection.SETTLE_UP -> tx.payerId != friendsVm.myUserId
                            ExpenseDirection.TOOK_UDHAR -> false
                            else -> true
                        }
                        accountAsk.ask(if (incoming) "Where did this money arrive?" else "Which account did it leave?", incoming) { accountId ->
                            friendsVm.confirmTransaction(txId, accountId)
                        }
                    },
                    onRejectTransaction = friendsVm::rejectTransaction,
                    onDeleteTransaction = friendsVm::deleteTransaction,
                    onRemoveFriend = {
                        friendsVm.removeFriend(detail.friend.id, detail.friend.friendshipId)
                        selectedConnectedId = null
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showConnectedExpense && selectedConnected != null,
            enter = M3NavMotion.formEnter(motionOn),
            exit = M3NavMotion.formExit(motionOn)
        ) {
            selectedConnected?.let { detail ->
                FriendEntryScreen(
                    friend = detail.friend,
                    initialDirection = expenseDirection,
                    onBack = { showConnectedExpense = false },
                    onSave = { direction, amount, description, note ->
                        if (direction == ExpenseDirection.SETTLE_UP) friendsVm.addExpense(detail.friend.id, direction, amount, description, note)
                        else accountAsk.ask(if (direction == ExpenseDirection.GAVE_UDHAR) "You gave money. From which account?" else "You got money. Into which account?",
                            incoming = direction == ExpenseDirection.TOOK_UDHAR) { accountId ->
                            friendsVm.addExpense(detail.friend.id, direction, amount, description, note, accountId)
                        }
                    }
                )
            }
        }
    }

    if (showAddOptions) FriendAddOptionsSheet(
        onDismiss = { showAddOptions = false },
        onAddPersonal = { showAddOptions = false; selectedPersonalName = null; showPersonalEntry = true },
        onScanFriend = { showAddOptions = false; showScanQr = true },
        onShareCode = { showAddOptions = false; showMyQr = true }
    )
    if (showPersonalEntry) RecordUdharDialog(
        initialName = selectedPersonalName.orEmpty(),
        busy = financeVm.busy.collectAsState().value,
        error = financeVm.error.collectAsState().value,
        onDismiss = { showPersonalEntry = false },
        onSave = { name, amount, direction, note ->
            val incoming = direction == "BORROWED" || direction == "RECEIVED"
            accountAsk.ask(if (incoming) "Into which account?" else "From which account?", incoming) { accountId ->
                financeVm.addUdhar(name, amount, direction, note, accountId) { showPersonalEntry = false }
            }
        }
    )
    if (showMyQr) MyQrCodeSheet(
        qrContent = friendsVm.myQrPayload,
        userName = friendsVm.myUserName,
        userEmail = friendsVm.myUserEmail,
        onDismiss = { showMyQr = false }
    )
    if (showScanQr) ScanFriendQrSheet(
        onDismiss = { showScanQr = false },
        onCodeScanned = friendsVm::connectFriendViaBarcode,
        onManualConnect = friendsVm::connectFriendViaManualInput
    )
}
