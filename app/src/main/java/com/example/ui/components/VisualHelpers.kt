package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ExpenseCategory
import com.example.data.model.TaskPriority
import com.example.ui.theme.PriorityHighContainerDark
import com.example.ui.theme.PriorityHighContainerLight
import com.example.ui.theme.PriorityHighDark
import com.example.ui.theme.PriorityHighLight
import com.example.ui.theme.PriorityLowContainerDark
import com.example.ui.theme.PriorityLowContainerLight
import com.example.ui.theme.PriorityLowDark
import com.example.ui.theme.PriorityLowLight
import com.example.ui.theme.PriorityMediumContainerDark
import com.example.ui.theme.PriorityMediumContainerLight
import com.example.ui.theme.PriorityMediumDark
import com.example.ui.theme.PriorityMediumLight
import com.example.ui.viewmodel.DataErrorType

@Composable
fun priorityColors(priority: TaskPriority): Pair<Color, Color> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    return when (priority) {
        TaskPriority.HIGH -> if (isDark) {
            PriorityHighDark to PriorityHighContainerDark
        } else {
            PriorityHighLight to PriorityHighContainerLight
        }
        TaskPriority.MEDIUM -> if (isDark) {
            PriorityMediumDark to PriorityMediumContainerDark
        } else {
            PriorityMediumLight to PriorityMediumContainerLight
        }
        TaskPriority.LOW -> if (isDark) {
            PriorityLowDark to PriorityLowContainerDark
        } else {
            PriorityLowLight to PriorityLowContainerLight
        }
    }
}

fun categoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.FOOD -> Icons.Outlined.Restaurant
    ExpenseCategory.TRANSPORT -> Icons.Outlined.DirectionsCar
    ExpenseCategory.BILLS -> Icons.Outlined.ReceiptLong
    ExpenseCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    ExpenseCategory.HEALTH -> Icons.Outlined.HealthAndSafety
    ExpenseCategory.ENTERTAINMENT -> Icons.Outlined.ConfirmationNumber
    ExpenseCategory.OTHER -> Icons.Outlined.MoreHoriz
}

@Composable
fun categoryAccentColor(category: ExpenseCategory): Color {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    return when (category) {
        ExpenseCategory.FOOD -> if (isDark) Color(0xFFF6AD55) else Color(0xFFC27803)
        ExpenseCategory.TRANSPORT -> if (isDark) Color(0xFF7BB8FF) else Color(0xFF2563EB)
        ExpenseCategory.BILLS -> if (isDark) Color(0xFFFC8181) else Color(0xFFC53030)
        ExpenseCategory.SHOPPING -> if (isDark) Color(0xFFD6BCFA) else Color(0xFF7C3AED)
        ExpenseCategory.HEALTH -> if (isDark) Color(0xFF68D391) else Color(0xFF15803D)
        ExpenseCategory.ENTERTAINMENT -> if (isDark) Color(0xFFF687B3) else Color(0xFFBE185D)
        ExpenseCategory.OTHER -> MaterialTheme.colorScheme.primary
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.size(64.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(16.dp)
                    .size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ErrorStateView(
    errorType: DataErrorType,
    modifier: Modifier = Modifier
) {
    val messageRes = when (errorType) {
        DataErrorType.PERMISSION_DENIED -> R.string.error_permission_denied
        DataErrorType.QUOTA_EXCEEDED -> R.string.error_quota_exceeded
        DataErrorType.GENERIC -> R.string.error_load_data
    }
    EmptyStateView(
        icon = Icons.Outlined.ErrorOutline,
        title = stringResource(R.string.app_name),
        body = stringResource(messageRes),
        modifier = modifier
    )
}
