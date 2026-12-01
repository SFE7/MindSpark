package com.mindspark.compose.features.whiteboard.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindspark.compose.features.whiteboard.model.Category
import com.mindspark.compose.features.whiteboard.model.Idea
import com.mindspark.compose.ui.components.MsButton
import com.mindspark.compose.ui.components.MsButtonKind
import com.mindspark.compose.ui.components.MsDialog
import com.mindspark.compose.ui.components.MsTextField
import com.mindspark.compose.ui.theme.MsColors
import com.mindspark.compose.ui.theme.MsFonts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdeasSheet(
    ideas: List<Idea>,
    categories: List<Category>,
    selectedCategoryId: Long?,
    searchQuery: String,
    sortBy: String,
    isOwner: Boolean,
    onDismiss: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (Long?) -> Unit,
    onSortChange: (String) -> Unit,
    onVoteToggle: (String) -> Unit,
    onIdeaClick: (Idea) -> Unit,
    onAddCategory: (String) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    canEdit: Boolean = true
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryTitle by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MsColors.Surface,
        contentColor = MsColors.Text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Room Ideas",
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MsColors.Text,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Search input
            MsTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = "Search ideas...",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Category filter chips row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("All") }
                        )
                    }
                    items(categories.distinctBy { it.id }, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { onCategorySelect(cat.id) },
                            label = { Text(cat.title) },
                            trailingIcon = if (canEdit && isOwner) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Category",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { onDeleteCategory(cat.id) }
                                    )
                                }
                            } else null
                        )
                    }
                }

                if (canEdit && isOwner) {
                    IconButton(onClick = { showAddCategoryDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add Category")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sort Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort: ", style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = {
                    onSortChange(if (sortBy == "createdAt") "voteCount" else "createdAt")
                }) {
                    Text(if (sortBy == "voteCount") "Most Voted" else "Newest")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Ideas list
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ideas, key = { it.id }) { idea ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onIdeaClick(idea) },
                        colors = CardDefaults.cardColors(containerColor = MsColors.SurfaceRaised)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = idea.title,
                                    fontFamily = MsFonts.Display,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = MsColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val desc = idea.description ?: idea.text
                                if (desc.isNotBlank()) {
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MsColors.TextSecondary
                                    )
                                }
                                if (idea.category != null) {
                                    Text(
                                        text = idea.category.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MsColors.PrimaryLight,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = if (canEdit) Modifier.clickable { onVoteToggle(idea.id) } else Modifier
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = "Vote",
                                    tint = if (idea.voted) MsColors.Primary else MsColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${idea.voteCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MsColors.Text
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        MsDialog(onDismissRequest = { showAddCategoryDialog = false }) {
            Text(
                text = "Add Category",
                fontFamily = MsFonts.Display,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MsColors.Text
            )
            Spacer(modifier = Modifier.height(12.dp))
            MsTextField(
                value = newCategoryTitle,
                onValueChange = { newCategoryTitle = it.take(40) },
                placeholder = "Title",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                MsButton(
                    onClick = { showAddCategoryDialog = false },
                    kind = MsButtonKind.Ghost
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                MsButton(
                    onClick = {
                        if (newCategoryTitle.isNotBlank()) {
                            onAddCategory(newCategoryTitle.trim())
                            newCategoryTitle = ""
                            showAddCategoryDialog = false
                        }
                    },
                    enabled = newCategoryTitle.isNotBlank()
                ) {
                    Text("Add")
                }
            }
        }
    }
}
