package com.focusguard.app.ui.challenge

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import kotlin.math.roundToInt

@Composable
internal fun SentenceTypingCard(
    actionDescription: String,
    sentence: String,
    typedText: String,
    matchingPrefix: Int,
    startsToday: Int,
    secondsLeft: Int,
    penaltyLeft: Int,
    canConfirm: Boolean,
    inputEnabled: Boolean,
    onTextChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val sizes = FocusTheme.sizes
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .imePadding()
            .padding(horizontal = sp.sm, vertical = sp.xxs),
        contentAlignment = Alignment.Center
    ) {
        val compact = maxHeight < sizes.rowTwoLine * 4
        val denseLayout = compact || LocalDensity.current.fontScale >= LARGE_FONT_SCALE
        val visibleHeight = maxHeight
        val margin = if (compact) sp.xxs else sp.md
        Surface(
            modifier = Modifier.widthIn(max = sizes.rowTwoLine * 5).fillMaxWidth().heightIn(max = visibleHeight),
            shape = RoundedCornerShape(FocusTheme.radii.dialog),
            color = c.surface1,
            border = BorderStroke(sizes.borderHairline, c.borderStrong)
        ) {
            Column(
                modifier = Modifier.padding(margin),
                verticalArrangement = Arrangement.spacedBy(if (compact) sp.xxs else sp.sm)
            ) {
                SentenceTypingHeader(actionDescription, startsToday, secondsLeft, penaltyLeft, denseLayout)
                TargetPassage(
                    sentence = sentence,
                    matchingPrefix = matchingPrefix,
                    modifier = Modifier.weight(1f),
                    compact = denseLayout
                )
                ChallengeEntry(typedText, sentence, inputEnabled, compact, onTextChange)
                val progress = stringResource(R.string.typing_challenge_progress, matchingPrefix, sentence.length)
                if (!denseLayout) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val hint = if (typedText.isEmpty() && inputEnabled) {
                            stringResource(R.string.typing_challenge_start_hint)
                        } else {
                            ""
                        }
                        Text(hint, Modifier.weight(1f), color = c.textSecondary, style = MaterialTheme.typography.labelSmall)
                        Text(progress, color = c.textPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(sp.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (denseLayout) Text(progress, color = c.textSecondary, style = MaterialTheme.typography.labelSmall)
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).heightIn(min = sizes.touchTargetMin),
                        contentPadding = PaddingValues(horizontal = sp.sm),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.textPrimary)
                    ) { Text(stringResource(R.string.typing_challenge_cancel)) }
                    Button(
                        onClick = onConfirm,
                        enabled = canConfirm,
                        modifier = Modifier.weight(1f).heightIn(min = sizes.touchTargetMin),
                        contentPadding = PaddingValues(horizontal = sp.sm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.accent, contentColor = c.onAccent,
                            disabledContainerColor = c.surface2, disabledContentColor = c.textDisabled
                        )
                    ) { Text(stringResource(R.string.typing_challenge_confirm)) }
                }
            }
        }
    }
}

private const val LARGE_FONT_SCALE = 1.5f

@Composable
private fun TargetPassage(sentence: String, matchingPrefix: Int, modifier: Modifier, compact: Boolean) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val annotated = remember(sentence, matchingPrefix, c.successSoft) {
        SentenceDiffUtils.target(sentence, matchingPrefix, c.successSoft)
    }
    val lineTop = layout?.let {
        it.getLineTop(it.getLineForOffset(matchingPrefix.coerceAtMost(sentence.lastIndex))).roundToInt()
    }
    LaunchedEffect(lineTop, scroll.maxValue) {
        if (lineTop != null) scroll.scrollTo(lineTop.coerceIn(0, scroll.maxValue))
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = c.surface1,
        border = BorderStroke(FocusTheme.sizes.borderHairline, c.borderSubtle)
    ) {
        Text(
            text = annotated,
            onTextLayout = { layout = it },
            color = c.danger,
            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().verticalScroll(scroll)
                .padding(horizontal = sp.sm, vertical = if (compact) sp.xxs else sp.sm)
        )
    }
}

@Composable
private fun ChallengeEntry(
    typed: String,
    sentence: String,
    enabled: Boolean,
    compact: Boolean,
    onTextChange: (String) -> Unit
) {
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val label = stringResource(R.string.typing_challenge_input)
    val shape = RoundedCornerShape(FocusTheme.radii.tile)
    val toolbar = LocalTextToolbar.current
    val noPasteToolbar = remember(toolbar) { NoPasteToolbar(toolbar) }
    val transform = remember(sentence, c.success, c.danger) {
        VisualTransformation { input ->
            TransformedText(SentenceDiffUtils.entry(input.text, sentence, c.success, c.danger), OffsetMapping.Identity)
        }
    }
    CompositionLocalProvider(LocalTextToolbar provides noPasteToolbar) {
        BasicTextField(
            value = typed,
            onValueChange = onTextChange,
            enabled = enabled,
            singleLine = compact,
            minLines = if (compact) 1 else 2,
            maxLines = if (compact) 1 else 2,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = c.textPrimary),
            visualTransformation = transform,
            cursorBrush = SolidColor(c.accent),
            modifier = Modifier.fillMaxWidth()
                .heightIn(min = FocusTheme.sizes.touchTargetMin)
                .onPreviewKeyEvent {
                    (it.isCtrlPressed && it.key == Key.V) || (it.isShiftPressed && it.key == Key.Insert)
                }
                .background(c.surface1, shape)
                .border(BorderStroke(FocusTheme.sizes.borderHairline, c.borderStrong), shape)
                .semantics { contentDescription = label },
            decorationBox = { entry ->
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = sp.sm, vertical = sp.xxs),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (typed.isEmpty()) {
                        Text(
                            label, color = c.textSecondary, style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    entry()
                }
            }
        )
    }
}

private class NoPasteToolbar(private val toolbar: TextToolbar) : TextToolbar by toolbar {
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        toolbar.showMenu(rect, onCopyRequested, null, onCutRequested, onSelectAllRequested)
    }
}
