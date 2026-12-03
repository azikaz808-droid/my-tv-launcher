package ru.azik.mytvlauncher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.azik.mytvlauncher.voice.SearchTarget

@Composable
fun VoiceMenuDialog(
    query: String,
    targets: List<SearchTarget>,
    onPick: (SearchTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            focused = true,
            tint = Color(0xF20A1220),
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .clip(RoundedCornerShape(28.dp)),
        ) {
            Column(modifier = Modifier.padding(26.dp)) {
                Text(
                    text = "Где искать?",
                    color = Color(0xFFF2F5FA),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "«$query»",
                    color = Color(0xFF7FB2FF),
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(16.dp))

                for (target in targets) {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onPick(target) }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Text(target.title, color = Color(0xFFE9EEF7), fontSize = 17.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Text("Отмена", color = Color(0x99D7E1F5), fontSize = 15.sp)
                }
            }
        }
    }
}
