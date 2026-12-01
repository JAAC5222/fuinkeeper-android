package com.example.finance.presentation.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.finance.R
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.util.formatMoney

@Composable
fun DeleteExpenseDialog(
    expense: SharedExpenseItem,
    isDeleting: Boolean,
    failed: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.shared_expense_delete_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(
                        R.string.shared_expense_delete_summary,
                        expense.comment.ifBlank { stringResource(R.string.shared_expense_no_comment) },
                        formatMoney(expense.amount),
                        expense.createdAt
                    )
                )
                Text(stringResource(R.string.shared_expense_delete_unlinked))
                if (expense.shares.any { it.paid > 0.0 }) {
                    Text(
                        stringResource(R.string.shared_expense_delete_has_payments),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (failed) {
                    Text(
                        stringResource(R.string.shared_expense_delete_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                if (isDeleting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
