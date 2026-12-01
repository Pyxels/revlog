package de.revlog.app.ui.expense

import androidx.annotation.StringRes
import de.revlog.app.R
import de.revlog.app.costs.ExpenseCategory

/** The name of an expense category, as shown in the form, the timeline and the detail. */
@get:StringRes
val ExpenseCategory.label: Int
    get() =
        when (this) {
            ExpenseCategory.Insurance -> R.string.category_insurance
            ExpenseCategory.Tax -> R.string.category_tax
            ExpenseCategory.Parts -> R.string.category_parts
            ExpenseCategory.Gear -> R.string.category_gear
            ExpenseCategory.Parking -> R.string.category_parking
            ExpenseCategory.Other -> R.string.category_other
        }
