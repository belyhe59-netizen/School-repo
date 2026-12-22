package org.bxkr.octodiary.components.changelog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.R

abstract class Changelog {
    abstract val elements: List<ChangelogItem>?

    @get:StringRes
    abstract val versionName: Int

    @get:StringRes
    abstract val versionShortname: Int

    @get:StringRes
    abstract val shortDescription: Int

    data class ChangelogItem(
        val composable: @Composable () -> Unit,
        @StringRes val title: Int,
        @StringRes val subtitle: Int,
    )

    companion object {
        val currentChangelog: Changelog = LocalCleanChangelog()
    }
}

private class LocalCleanChangelog : Changelog() {
    override val versionName: Int = R.string.c300_version_name
    override val versionShortname: Int = R.string.c300_version_shortname
    override val shortDescription: Int = R.string.c300_description
    override val elements: List<ChangelogItem> = listOf(
        ChangelogItem(
            composable = { ChangelogIconHero(Icons.Rounded.Lock) },
            title = R.string.c300_privacy_title,
            subtitle = R.string.c300_privacy_subtitle
        ),
        ChangelogItem(
            composable = { ChangelogIconHero(Icons.Rounded.School) },
            title = R.string.c300_features_title,
            subtitle = R.string.c300_features_subtitle
        ),
        ChangelogItem(
            composable = { ChangelogIconHero(Icons.Rounded.AutoAwesome) },
            title = R.string.c300_fixes_title,
            subtitle = R.string.c300_fixes_subtitle
        )
    )
}

@Composable
private fun ChangelogIconHero(icon: ImageVector) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}
