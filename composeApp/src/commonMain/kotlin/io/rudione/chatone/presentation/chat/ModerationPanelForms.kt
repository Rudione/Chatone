package io.rudione.chatone.presentation.chat

import chatone.composeapp.generated.resources.ui_cost
import chatone.composeapp.generated.resources.ui_delete_reward
import chatone.composeapp.generated.resources.ui_new_reward_title
import chatone.composeapp.generated.resources.ui_option
import chatone.composeapp.generated.resources.ui_refresh_rewards
import chatone.composeapp.generated.resources.ui_remove_option
import chatone.composeapp.generated.resources.ui_title
import chatone.composeapp.generated.resources.Res
import chatone.composeapp.generated.resources.mod_panel_points_broadcaster_only
import chatone.composeapp.generated.resources.mod_panel_rewards_loading
import chatone.composeapp.generated.resources.mod_panel_rewards_empty
import chatone.composeapp.generated.resources.mod_panel_rewards_failed
import chatone.composeapp.generated.resources.mod_panel_reward_create_failed
import chatone.composeapp.generated.resources.mod_panel_reward_resume
import chatone.composeapp.generated.resources.mod_panel_reward_pause
import chatone.composeapp.generated.resources.create
import chatone.composeapp.generated.resources.poll_option_placeholder
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import io.rudione.chatone.presentation.components.ChatoneIconButton
import io.rudione.chatone.icons.lucide.Lucide
import io.rudione.chatone.icons.lucide.Pause
import io.rudione.chatone.icons.lucide.Play
import io.rudione.chatone.icons.lucide.Plus
import io.rudione.chatone.icons.lucide.RefreshCw
import io.rudione.chatone.icons.lucide.X
import io.rudione.chatone.data.remote.TwitchApiClient
import io.rudione.chatone.data.remote.dto.CustomRewardData
import io.rudione.chatone.util.Result
import org.koin.compose.koinInject

@Composable
internal fun ChannelPointsSection(
    accessToken: String,
    channelId: String,
    isBroadcaster: Boolean
) {
    val apiClient: TwitchApiClient = koinInject()
    val scope = rememberCoroutineScope()
    var rewards by remember {
        mutableStateOf<List<CustomRewardData>>(
            emptyList()
        )
    }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var newTitle by remember { mutableStateOf("") }
    var newCost by remember { mutableStateOf("") }

    var manageableIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun reload() {
        if (accessToken.isBlank() || channelId.isBlank()) return
        loading = true; error = null
        scope.launch {
            when (val r = apiClient.getCustomRewards(accessToken, channelId)) {
                is Result.Success -> rewards = r.data.data
                is Result.Error ->
                    error = r.exception.message ?: getString(Res.string.mod_panel_rewards_failed)

                else -> {}
            }

            when (val m =
                apiClient.getCustomRewards(accessToken, channelId, onlyManageable = true)) {
                is Result.Success ->
                    manageableIds = m.data.data.map { it.id }.toSet()

                else -> {}
            }
            loading = false
        }
    }

    SideEffect(Unit) { reload() }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        if (!isBroadcaster) {
            Text(
                stringResource(Res.string.mod_panel_points_broadcaster_only),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }
        when {
            loading -> Text(
                stringResource(Res.string.mod_panel_rewards_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            error != null -> Text(
                error ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )

            rewards.isEmpty() -> Text(
                stringResource(Res.string.mod_panel_rewards_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            else -> rewards.take(12).forEach { reward ->
                val manageable = reward.id in manageableIds
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                parseHexColorOrDefault(
                                    reward.backgroundColor,
                                    MaterialTheme.colorScheme.primary
                                )
                            )
                    )
                    Text(
                        reward.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${reward.cost}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!reward.isEnabled || reward.isPaused) {
                        Text(
                            if (reward.isPaused) "paused" else "off",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                    if (manageable) {
                        ChatoneIconButton(
                            onClick = {
                                scope.launch {
                                    val r = apiClient.updateCustomReward(
                                        accessToken, channelId, reward.id,
                                        isPaused = !reward.isPaused
                                    )
                                    if (r is Result.Error)
                                        error = "Update failed: ${r.exception.message}"
                                    reload()
                                }
                            },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                if (reward.isPaused) Lucide.Play else Lucide.Pause,
                                contentDescription = stringResource(if (reward.isPaused) Res.string.mod_panel_reward_resume else Res.string.mod_panel_reward_pause),
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        ChatoneIconButton(
                            onClick = {
                                scope.launch {
                                    val r = apiClient.deleteCustomReward(
                                        accessToken,
                                        channelId,
                                        reward.id
                                    )
                                    if (r is Result.Error)
                                        error = "Delete failed: ${r.exception.message}"
                                    reload()
                                }
                            },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(
                                Lucide.X,
                                contentDescription = stringResource(Res.string.ui_delete_reward),
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompactModField(
                value = newTitle,
                onValueChange = { newTitle = it.take(45) },
                placeholder = stringResource(Res.string.ui_new_reward_title),
                modifier = Modifier.weight(1f)
            )
            CompactModField(
                value = newCost,
                onValueChange = { newCost = it.filter { c -> c.isDigit() }.take(7) },
                placeholder = stringResource(Res.string.ui_cost),
                modifier = Modifier.width(76.dp),
                numeric = true
            )
            FilledTonalButton(
                onClick = {
                    val cost = newCost.toIntOrNull() ?: return@FilledTonalButton
                    if (newTitle.isBlank() || cost < 1) return@FilledTonalButton
                    scope.launch {
                        when (val r = apiClient.createCustomReward(
                            accessToken,
                            channelId,
                            newTitle.trim(),
                            cost
                        )) {
                            is Result.Success -> {
                                newTitle = ""; newCost = ""
                                reload()
                            }

                            is Result.Error ->
                                error = r.exception.message ?: getString(Res.string.mod_panel_reward_create_failed)

                            else -> {}
                        }
                    }
                },
                enabled = newTitle.isNotBlank() && (newCost.toIntOrNull() ?: 0) > 0,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 10.dp)
            ) {
                Text(stringResource(Res.string.create), style = MaterialTheme.typography.labelSmall)
            }
            ChatoneIconButton(onClick = { reload() }, modifier = Modifier.size(26.dp)) {
                Icon(
                    Lucide.RefreshCw,
                    contentDescription = stringResource(Res.string.ui_refresh_rewards),
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            "Rewards created here can be managed by Chatone; dashboard-created ones are read-only (Twitch API limitation).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        )
    }
}

private fun parseHexColorOrDefault(hex: String, fallback: Color): Color = try {
    if (hex.startsWith("#") && (hex.length == 7 || hex.length == 9)) {
        val v = hex.removePrefix("#").toLong(16)
        if (hex.length == 7) Color(0xFF000000 or v) else Color(v)
    } else fallback
} catch (_: Exception) {
    fallback
}

@Composable
internal fun CompactModField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    numeric: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor =
        if (isFocused) accent.copy(alpha = 0.6f)
        else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = interactionSource,
        textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(accent),
        keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number)
        else KeyboardOptions.Default,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp)),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxSize()
                    .padding(start = 10.dp, end = if (trailing != null) 2.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
                trailing?.invoke(this)
            }
        }
    )
}

@Composable
internal fun PollPredictionForm(
    title: String,
    onTitleChange: (String) -> Unit,
    duration: String,
    onDurationChange: (String) -> Unit,
    durationLabel: String,
    options: String,
    onOptionsChange: (String) -> Unit,
    optionsLabel: String,
    submitLabel: String,
    submitColor: Color,
    onSubmit: () -> Unit,
    maxOptions: Int = 5
) {
    val rows = remember(options) {
        val initial = options.lines().filter { it.isNotEmpty() }
        val seed = if (initial.size >= 2) initial else (initial + List(2 - initial.size) { "" })
        mutableStateListOf<String>().apply { addAll(seed) }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(submitColor.copy(alpha = 0.05f))
            .border(1.dp, submitColor.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompactModField(
                value = title,
                onValueChange = onTitleChange,
                placeholder = stringResource(Res.string.ui_title),
                modifier = Modifier.weight(1f),
                accent = submitColor
            )
            CompactModField(
                value = duration,
                onValueChange = onDurationChange,
                placeholder = durationLabel.substringBefore(" ("),
                modifier = Modifier.width(76.dp),
                accent = submitColor,
                numeric = true
            )
        }
        rows.forEachIndexed { idx, value ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CompactModField(
                    value = value,
                    onValueChange = { v ->
                        rows[idx] = v
                        onOptionsChange(rows.joinToString("\n"))
                    },
                    placeholder = stringResource(Res.string.ui_option, idx + 1),
                    modifier = Modifier.weight(1f),
                    accent = submitColor
                )
                if (rows.size > 2) {
                    ChatoneIconButton(
                        onClick = {
                            rows.removeAt(idx)
                            onOptionsChange(rows.joinToString("\n"))
                        },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            Lucide.X,
                            contentDescription = stringResource(Res.string.ui_remove_option),
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (rows.size < maxOptions) {
                FilledTonalButton(
                    onClick = {
                        rows.add("")
                        onOptionsChange(rows.joinToString("\n"))
                    },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = submitColor.copy(alpha = 0.10f),
                        contentColor = submitColor
                    )
                ) {
                    Icon(Lucide.Plus, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(Res.string.poll_option_placeholder),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            FilledTonalButton(
                onClick = onSubmit,
                modifier = Modifier.weight(1f).height(32.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = submitColor.copy(alpha = 0.2f),
                    contentColor = submitColor
                )
            ) {
                Text(
                    submitLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
