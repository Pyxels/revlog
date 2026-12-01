package de.revlog.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.revlog.app.R
import de.revlog.app.format.formatDate
import de.revlog.app.format.groupingSeparator
import de.revlog.app.ui.feedback.FeedbackButton
import de.revlog.app.ui.feedback.feedbackButtonShown
import de.revlog.app.ui.icons.RevlogIcons
import de.revlog.app.ui.theme.RevlogTheme
import java.time.LocalDate

/**
 * Header of a form: close without saving, the title and a subtitle naming the vehicle, if there is one. With
 * [onDelete] a delete button sits at the end, labelled [deleteLabel].
 */
@Composable
fun FormHeader(
    title: String,
    subtitle: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    deleteLabel: String = "",
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 4.dp, end = if (onDelete != null || feedbackButtonShown()) 4.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevlogIconButton(RevlogIcons.Close, stringResource(R.string.form_close), onClose)
        Column(Modifier.weight(1f)) {
            Text(title.uppercase(), style = RevlogTheme.typography.formTitle, color = RevlogTheme.colors.text)
            if (subtitle != null) {
                Text(subtitle.uppercase(), style = RevlogTheme.typography.labelWide, color = RevlogTheme.colors.muted)
            }
        }
        if (onDelete != null) RevlogIconButton(RevlogIcons.Trash, deleteLabel, onDelete)
        FeedbackButton()
    }
}

/** A form screen: header, the fields, and the primary action in a bar at the bottom. */
@Composable
fun FormScaffold(
    header: @Composable () -> Unit,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val line = RevlogTheme.colors.line
    val hairline = RevlogTheme.shapes.hairline
    Column(modifier = modifier) {
        header()
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = fields,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawBehind { drawRect(line, size = Size(size.width, hairline.toPx())) }
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp),
        ) { action() }
    }
}

/** The line under a field: a hint, or in its place an error or a warning. */
sealed interface FieldNote {
    val text: String

    data class Hint(
        override val text: String,
    ) : FieldNote

    data class Error(
        override val text: String,
    ) : FieldNote

    data class Warning(
        override val text: String,
    ) : FieldNote
}

/** Label, input well and note line of one form field. */
@Composable
fun FormField(
    label: String,
    focused: Boolean,
    note: FieldNote?,
    modifier: Modifier = Modifier,
    well: @Composable () -> Unit,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label.uppercase(),
            style = RevlogTheme.typography.section,
            color = if (focused) RevlogTheme.colors.accent else RevlogTheme.colors.muted,
        )
        well()
        if (note != null) {
            Text(
                text = note.text,
                style = RevlogTheme.typography.bodySmall,
                color =
                    when (note) {
                        is FieldNote.Hint -> RevlogTheme.colors.muted
                        is FieldNote.Error -> RevlogTheme.colors.overdue
                        is FieldNote.Warning -> RevlogTheme.colors.accent
                    },
            )
        }
    }
}

/** Kind of text a [TextWell] takes. */
enum class WellInput { Text, Code, Digits, Decimal }

/**
 * An inset input well. [large] wells (60 dp, big monospace numbers) are for the values a form is about; the
 * unit sits inside the well.
 */
@Composable
fun TextWell(
    label: String,
    state: TextFieldState,
    modifier: Modifier = Modifier,
    input: WellInput = WellInput.Text,
    note: FieldNote? = null,
    unit: String? = null,
    large: Boolean = false,
    multiLine: Boolean = false,
    maxLength: Int = 60,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val textStyle =
        when {
            large -> RevlogTheme.typography.numberLarge
            input == WellInput.Digits || input == WellInput.Decimal -> RevlogTheme.typography.numberInput
            else -> RevlogTheme.typography.body
        }
    val separator = groupingSeparator()
    val groupThousands = remember(separator) { groupThousands(separator) }
    FormField(label = label, focused = focused, note = note, modifier = modifier) {
        BasicTextField(
            state = state,
            modifier = Modifier.focusRequester(focusRequester),
            textStyle = textStyle.copy(color = RevlogTheme.colors.text),
            cursorBrush = SolidColor(RevlogTheme.colors.accent),
            lineLimits =
                if (multiLine) {
                    TextFieldLineLimits.MultiLine(
                        maxHeightInLines = 6,
                    )
                } else {
                    TextFieldLineLimits.SingleLine
                },
            interactionSource = interaction,
            keyboardOptions = input.keyboardOptions(),
            inputTransformation = input.transformation(maxLength),
            outputTransformation = if (input == WellInput.Digits && large) groupThousands else null,
            decorator = { field ->
                Well(
                    height = if (large) 60.dp else 48.dp,
                    focused = focused,
                    error = note is FieldNote.Error,
                    verticalPadding = if (multiLine) 12.dp else 0.dp,
                ) {
                    Box(Modifier.weight(1f)) { field() }
                    if (unit != null) {
                        Text(unit.uppercase(), style = RevlogTheme.typography.unit, color = RevlogTheme.colors.muted)
                    }
                }
            },
        )
    }
}

private fun WellInput.keyboardOptions() =
    when (this) {
        WellInput.Text -> {
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
        }

        WellInput.Code -> {
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
            )
        }

        WellInput.Digits -> {
            KeyboardOptions(keyboardType = KeyboardType.Number)
        }

        WellInput.Decimal -> {
            KeyboardOptions(keyboardType = KeyboardType.Decimal)
        }
    }

private fun WellInput.transformation(maxLength: Int): InputTransformation {
    val length = InputTransformation.maxLength(maxLength)
    return when (this) {
        WellInput.Text, WellInput.Code -> {
            length
        }

        WellInput.Digits -> {
            length.then { if (!asCharSequence().all(Char::isDigit)) revertAllChanges() }
        }

        WellInput.Decimal -> {
            length.then { if (!asCharSequence().all { it in '0'..'9' || it == '.' || it == ',' }) revertAllChanges() }
        }
    }
}

/** "24589" shows as "24,589" (or "24.589" with a German locale); the stored text stays plain digits. */
private fun groupThousands(separator: Char) =
    OutputTransformation {
        var position = length - 3
        while (position > 0) {
            insert(position, separator.toString())
            position -= 3
        }
    }

@Composable
private fun Well(
    height: Dp,
    focused: Boolean,
    error: Boolean,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RevlogTheme.shapes.well
    val borderWidth = if (focused) RevlogTheme.shapes.hairline * 2 else RevlogTheme.shapes.hairline
    val borderColor =
        when {
            focused -> RevlogTheme.colors.accent
            error -> RevlogTheme.colors.overdue
            else -> RevlogTheme.colors.line
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .clip(shape)
                .background(RevlogTheme.colors.ground)
                .border(borderWidth, borderColor, shape)
                .padding(horizontal = 15.dp - borderWidth, vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/**
 * A date well that opens the date picker. Dates after [today] cannot be picked. With [onClear] the date is
 * optional and can be removed again.
 */
@Composable
fun DateWell(
    label: String,
    date: LocalDate,
    today: LocalDate,
    pickerOpen: Boolean,
    onOpenPicker: (Boolean) -> Unit,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
) {
    val dateText = formatDate(date)
    val changeLabel = stringResource(R.string.form_date_change, label, dateText)
    FormField(label = label, focused = pickerOpen, note = null, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RevlogTheme.shapes.well)
                    .clickable(role = Role.Button) { onOpenPicker(true) }
                    .semantics(mergeDescendants = true) { contentDescription = changeLabel },
            ) {
                Well(height = 48.dp, focused = pickerOpen, error = false) {
                    Text(dateText, style = RevlogTheme.typography.numberInput, color = RevlogTheme.colors.text)
                    Text(
                        text = if (date == today) stringResource(R.string.form_date_today).uppercase() else "",
                        style = RevlogTheme.typography.labelWide,
                        color = RevlogTheme.colors.muted,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        RevlogIcons.Calendar,
                        contentDescription = null,
                        tint = RevlogTheme.colors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (onClear != null) {
                RevlogIconButton(RevlogIcons.Close, stringResource(R.string.form_date_clear, label), onClear)
            }
        }
    }
    if (pickerOpen) {
        RevlogDatePicker(
            initial = date,
            today = today,
            onDismiss = { onOpenPicker(false) },
            onPick = {
                onPick(it)
                onOpenPicker(false)
            },
        )
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

/** The system-style date picker, limited to dates up to [today]. */
@Composable
fun RevlogDatePicker(
    initial: LocalDate?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val lastMillis = today.toEpochDay() * MILLIS_PER_DAY
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = (initial ?: today).toEpochDay() * MILLIS_PER_DAY,
            yearRange = 1900..today.year,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= lastMillis
                },
        )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(it / MILLIS_PER_DAY)) } ?: onDismiss()
            }) { Text(stringResource(R.string.form_date_ok).uppercase(), style = RevlogTheme.typography.button) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.form_date_cancel).uppercase(), style = RevlogTheme.typography.button)
            }
        },
    ) { DatePicker(state = state) }
}

/** One choice out of a few, as a row of segments; the selected one is filled and carries a check mark. */
@Composable
fun <T> ChoiceField(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormField(label = label, focused = false, note = null, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val shape = RevlogTheme.shapes.button
                Row(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(shape)
                            .background(if (isSelected) RevlogTheme.colors.accent else RevlogTheme.colors.panel)
                            .border(
                                RevlogTheme.shapes.hairline,
                                if (isSelected) RevlogTheme.colors.accent else RevlogTheme.colors.line,
                                shape,
                            ).selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option) },
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val color = if (isSelected) RevlogTheme.colors.onAccent else RevlogTheme.colors.text
                    if (isSelected) {
                        Icon(
                            RevlogIcons.Check,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(optionLabel(option).uppercase(), style = RevlogTheme.typography.button, color = color)
                }
            }
        }
    }
}

/** Any number of choices out of a list, as toggles that wrap; selected ones are filled and carry a check mark. */
@Composable
fun <T> MultiChoiceField(
    label: String,
    options: List<T>,
    selected: Set<T>,
    optionLabel: (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
    note: FieldNote? = null,
) {
    FormField(label = label, focused = false, note = note, modifier = modifier) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option in selected
                ChoiceChip(
                    text = optionLabel(option),
                    selected = isSelected,
                    toggle = true,
                    onClick = { onToggle(option) },
                )
            }
        }
    }
}

/**
 * One choice out of more than fit in a row, as chips that wrap; the selected one is filled and carries a check mark.
 * [selected] may be null while nothing is picked yet. [focusRequester] lets saving move focus to the field.
 */
@Composable
fun <T> WrappingChoiceField(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    note: FieldNote? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    FormField(label = label, focused = focused, note = note, modifier = modifier) {
        FlowRow(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .focusable(interactionSource = interaction)
                    .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                ChoiceChip(
                    text = optionLabel(option),
                    selected = isSelected,
                    toggle = false,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

/**
 * A 48 dp chip, filled with a check mark while [selected]. A [toggle] chip is a checkbox (one of many), otherwise a
 * radio button (one of one).
 */
@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    toggle: Boolean,
    onClick: () -> Unit,
) {
    val shape = RevlogTheme.shapes.button
    Row(
        modifier =
            Modifier
                .height(48.dp)
                .clip(shape)
                .background(if (selected) RevlogTheme.colors.accent else RevlogTheme.colors.panel)
                .border(
                    RevlogTheme.shapes.hairline,
                    if (selected) RevlogTheme.colors.accent else RevlogTheme.colors.line,
                    shape,
                ).then(
                    if (toggle) {
                        Modifier.toggleable(value = selected, role = Role.Checkbox) { onClick() }
                    } else {
                        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                    },
                ).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (selected) RevlogTheme.colors.onAccent else RevlogTheme.colors.text
        if (selected) {
            Icon(
                RevlogIcons.Check,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(text, style = RevlogTheme.typography.body, color = color)
    }
}

/** The typed text without surrounding blanks, or null when nothing is left. */
fun TextFieldState.trimmedOrNull(): String? = text.toString().trim().ifEmpty { null }
