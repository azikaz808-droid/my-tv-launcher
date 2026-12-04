package ru.azik.mytvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.azik.mytvlauncher.data.AppEntry

@Composable
fun AllAppsScreen(
    apps: List<AppEntry>,
    onOpen: (AppEntry) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val gridState = rememberLazyGridState()
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(350)
        runCatching { firstFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0B1221), Color(0xFF04070D)))
            )
            .padding(horizontal = 56.dp, vertical = 36.dp),
    ) {
        Text(
            text = "Все приложения",
            color = Color(0xFFF2F5FA),
            fontSize = 34.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "${apps.size} приложений",
            color = Color(0x99D7E1F5),
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(24.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            state = gridState,
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            items(apps.size) { index ->
                val entry = apps[index]
                AppTile(
                    title = entry.title,
                    icon = entry.icon,
                    packageName = entry.packageName,
                    installed = true,
                    compact = true,
                    labelSize = 20.sp,
                    labelBold = true,
                    onClick = { onOpen(entry) },
                    modifier = Modifier
                        .size(width = 184.dp, height = 224.dp)
                        .then(
                            if (index == 0) Modifier.focusRequester(firstFocus) else Modifier
                        ),
                )
            }
        }
    }
}
