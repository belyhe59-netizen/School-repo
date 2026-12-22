package org.bxkr.octodiary

import android.content.Context
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.network.MESLoginService
import org.bxkr.octodiary.network.MySchoolLoginService
import org.bxkr.octodiary.network.MySchoolLoginService.logInWithPassword
import org.bxkr.octodiary.ui.cosmic.LiquidGlassButton

enum class Diary(
    @StringRes val title: Int,
    val icon: ImageVector,
    @ColorRes val primaryLogGradientColors: List<Int>,
    @StringRes val primaryLogInLabel: Int,
    val primaryLogInFunction: (Context) -> Unit,
    val alternativeLogIn: @Composable (Modifier) -> Unit,
) {
    MySchool(
        R.string.myschool,
        Icons.Rounded.Landscape,
        listOf(R.color.blue, R.color.red),
        R.string.log_in_on_gosuslugi,
        { MySchoolLoginService.logInWithEsia(it, MySchool) },
        @Composable { modifier ->
            val context = LocalContext.current
            Column(
                modifier = modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassButton(
                    text = stringResource(id = R.string.log_in_by_password),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { logInWithPassword(context) }
                )
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        logInWithPassword(
                            context,
                            demo = true,
                            demoDiary = MySchool
                        )
                    }
                ) {
                    Text(
                        text = stringResource(id = R.string.demo_mode),
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        }
    ),
    MES(
        R.string.mes,
        Icons.Rounded.LocationCity,
        listOf(R.color.mosru_primary, R.color.mosru_primary),
        R.string.log_in_on_mosru,
        { ctx ->
            MESLoginService.logInWithMosRu(ctx) { err ->
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(
                        ctx,
                        "Ошибка входа mos.ru: $err",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        },
        @Composable { modifier ->
            val context = LocalContext.current
            Column(
                modifier = modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassButton(
                    text = stringResource(id = R.string.log_in_on_gosuslugi),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { MySchoolLoginService.logInWithEsia(context, MES) }
                )
            }
        }
    )
}
