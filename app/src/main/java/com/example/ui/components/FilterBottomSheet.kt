package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.FilterState
import com.example.ui.util.Strings

val INDIAN_STATES = listOf(
    "All India",
    "Madhya Pradesh",
    "Uttar Pradesh",
    "Bihar",
    "Rajasthan",
    "Maharashtra",
    "Delhi",
    "Haryana",
    "Punjab",
    "West Bengal"
)

val EDUCATION_LEVELS = listOf(
    "All",
    "Class 8-10",
    "Class 11-12",
    "Undergraduate",
    "Postgraduate",
    "PhD"
)

val RESERVATION_CATEGORIES = listOf(
    "All",
    "General",
    "OBC",
    "SC",
    "ST",
    "EWS",
    "Minority"
)

val GENDERS = listOf(
    "All",
    "Male",
    "Female"
)

val SORT_OPTIONS = listOf(
    "DEADLINE" to "Nearest Deadline First",
    "NEWEST" to "Newest Listings First",
    "A_TO_Z" to "Alphabetical (A-Z)"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    currentFilter: FilterState,
    isHindi: Boolean,
    onApply: (FilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var stateFilter by remember { mutableStateOf(currentFilter.state) }
    var eduFilter by remember { mutableStateOf(currentFilter.educationLevel) }
    var catFilter by remember { mutableStateOf(currentFilter.reservationCategory) }
    var genderFilter by remember { mutableStateOf(currentFilter.gender) }
    var sortFilter by remember { mutableStateOf(currentFilter.sortBy) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("filter_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = Strings.get("filter", isHindi),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = {
                        stateFilter = "All India"
                        eduFilter = "All"
                        catFilter = "All"
                        genderFilter = "All"
                        sortFilter = "DEADLINE"
                        onReset()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = Strings.get("clear_filters", isHindi), fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // State Section
            FilterSectionHeader(title = Strings.get("state_label", isHindi))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                INDIAN_STATES.forEach { state ->
                    FilterChip(
                        selected = stateFilter == state,
                        onClick = { stateFilter = state },
                        label = { Text(state, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Education Level Section
            FilterSectionHeader(title = Strings.get("education_label", isHindi))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EDUCATION_LEVELS.forEach { edu ->
                    FilterChip(
                        selected = eduFilter == edu,
                        onClick = { eduFilter = edu },
                        label = { Text(edu, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Reservation Category Section
            FilterSectionHeader(title = Strings.get("category_label", isHindi))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RESERVATION_CATEGORIES.forEach { category ->
                    FilterChip(
                        selected = catFilter == category,
                        onClick = { catFilter = category },
                        label = { Text(category, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Gender Section
            FilterSectionHeader(title = Strings.get("gender_label", isHindi))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GENDERS.forEach { gender ->
                    FilterChip(
                        selected = genderFilter == gender,
                        onClick = { genderFilter = gender },
                        label = { Text(gender, fontSize = 12.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sort By Section
            FilterSectionHeader(title = Strings.get("sort_by", isHindi))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SORT_OPTIONS.forEach { (key, label) ->
                    val isSelected = sortFilter == key
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { sortFilter = key }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isHindi) {
                                    when (key) {
                                        "DEADLINE" -> Strings.get("sort_deadline", true)
                                        "NEWEST" -> Strings.get("sort_newest", true)
                                        else -> Strings.get("sort_az", true)
                                    }
                                } else label,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = Strings.get("cancel", isHindi))
                }

                Button(
                    onClick = {
                        onApply(
                            currentFilter.copy(
                                state = stateFilter,
                                educationLevel = eduFilter,
                                reservationCategory = catFilter,
                                gender = genderFilter,
                                sortBy = sortFilter
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("apply_filter_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = if (isHindi) "फ़िल्टर लागू करें" else "Apply Filters")
                }
            }
        }
    }
}

@Composable
fun FilterSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
private fun TextButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = Color.Transparent,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            content()
        }
    }
}
