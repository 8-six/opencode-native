package dev.eightsix.opencode.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.model.Project
import dev.eightsix.opencode.core.ui.OcIconBadge
import dev.eightsix.opencode.core.ui.OcModalSheet
import dev.eightsix.opencode.core.ui.OcRow
import dev.eightsix.opencode.core.ui.groupedShape

internal enum class ProjectPick { NewSession, Files }

/** The "Choose a project" / "Browse files" sheet opened from Home's new-session and browse-files actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProjectPickerSheet(
    mode: ProjectPick,
    projects: List<Project>,
    onPick: (Project) -> Unit,
    onOtherFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    OcModalSheet(onDismissRequest = onDismiss) {
        ProjectPickerContent(mode, projects, onPick, onOtherFolder)
    }
}

/** Body of [ProjectPickerSheet]: grouped tonal folder cards, mono paths with middle ellipsis and nav-bar clearance. */
@Composable
internal fun ProjectPickerContent(
    mode: ProjectPick,
    projects: List<Project>,
    onPick: (Project) -> Unit,
    onOtherFolder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addOther = mode == ProjectPick.NewSession
    val total = projects.size + if (addOther) 1 else 0
    Column(modifier.fillMaxWidth().navigationBarsPadding()) {
        Text(
            stringResource(if (mode == ProjectPick.Files) R.string.home_browse_files else R.string.home_choose_project),
            Modifier
                .padding(horizontal = OcDimens.sizes.rowPadH)
                .padding(top = 4.dp, bottom = 12.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        if (total == 0) {
            Text(
                stringResource(R.string.home_no_projects),
                Modifier.padding(horizontal = OcDimens.sizes.rowPadH, vertical = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                Modifier.fillMaxWidth().testTag("project-picker-list"),
                contentPadding = PaddingValues(start = OcDimens.sizes.rowPadH, end = OcDimens.sizes.rowPadH, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(OcDimens.seam),
            ) {
                itemsIndexed(projects, key = { _, p -> p.id }) { index, project ->
                    val path = project.canonical.takeIf { it.isNotBlank() && it != project.displayName }
                    FolderCard(
                        title = project.displayName,
                        icon = OcIcons.Folder,
                        path = path,
                        supporting = null,
                        onClick = { onPick(project) },
                        shape = groupedShape(index, total),
                    )
                }
                if (addOther) {
                    item(key = "other-folder") {
                        FolderCard(
                            title = stringResource(R.string.home_other_folder),
                            icon = OcIcons.Add,
                            path = null,
                            supporting = stringResource(R.string.home_other_folder_hint),
                            onClick = onOtherFolder,
                            shape = groupedShape(projects.size, total),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCard(
    title: String,
    icon: Int,
    path: String?,
    supporting: String?,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = shape,
    ) {
        OcRow(
            title,
            Modifier.clickable(role = Role.Button, onClick = onClick),
            supporting = supporting,
            leading = { OcIconBadge(icon) },
            below =
                path?.let {
                    {
                        Text(
                            it,
                            fontFamily =
                                dev.eightsix.opencode.core.ui
                                    .ocMonoFamily(),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                        )
                    }
                },
            titleMaxLines = 1,
        )
    }
}
