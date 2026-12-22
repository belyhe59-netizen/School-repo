package org.bxkr.octodiary.screens.navsections.profile

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.bxkr.octodiary.DataService
import org.bxkr.octodiary.R
import org.bxkr.octodiary.TextWithIcon
import org.bxkr.octodiary.fullName
import org.bxkr.octodiary.ui.adaptive.LocalAdaptiveMetrics
import org.bxkr.octodiary.ui.cosmic.LiquidGlassCard
import org.bxkr.octodiary.watch.watchRotaryLazyScroll

@Composable
fun School() {
    if (!DataService.hasSchoolInfo) return
    val context = LocalContext.current
    val metrics = LocalAdaptiveMetrics.current
    val schoolInfo = DataService.schoolInfo
    var teachersExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (metrics.isWatch) Modifier.watchRotaryLazyScroll(listState) else Modifier)
            .padding(horizontal = if (metrics.isWatch) 6.dp else 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "school_main") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = schoolInfo.name.ifBlank { stringResource(R.string.school) },
                    style = if (metrics.isWatch) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                val principal = schoolInfo.principal?.trim()?.takeIf { it.isNotBlank() }
                if (principal != null) {
                    Spacer(Modifier.height(6.dp))
                    TextWithIcon(icon = Icons.Rounded.Person) {
                        Text(
                            text = "Директор: $principal",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
                val fullAddress = schoolInfo.address.address?.takeIf { it.isNotBlank() }
                if (fullAddress != null) {
                    Spacer(Modifier.height(4.dp))
                    TextWithIcon(icon = Icons.Rounded.LocationCity) {
                        Text(
                            fullAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("geo:0,0?q=${Uri.encode(fullAddress)}")
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
                val phone = schoolInfo.phone
                if (!phone.isNullOrBlank()) {
                    val cleanPhone = phone.trim()
                    val dialUri = if (cleanPhone.startsWith("+") || cleanPhone.startsWith("8")) {
                        "tel:$cleanPhone"
                    } else {
                        "tel:+7$cleanPhone"
                    }
                    Spacer(Modifier.height(4.dp))
                    TextWithIcon(icon = Icons.Rounded.Phone) {
                        Text(
                            if (cleanPhone.startsWith("+") || cleanPhone.startsWith("8")) cleanPhone else "+7 $cleanPhone",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(dialUri)))
                                }
                            }
                        )
                    }
                }
                val email = schoolInfo.email
                if (!email.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    TextWithIcon(icon = Icons.Rounded.AlternateEmail) {
                        Text(
                            email,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("mailto:$email")))
                                }
                            }
                        )
                    }
                }
                val website = schoolInfo.websiteLink
                if (!website.isNullOrBlank()) {
                    val url = if (website.startsWith("http://") || website.startsWith("https://")) {
                        website
                    } else {
                        "https://$website"
                    }
                    Spacer(Modifier.height(4.dp))
                    TextWithIcon(icon = Icons.Rounded.Language) {
                        Text(
                            website,
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = TextDecoration.Underline,
                            color = Color.White,
                            modifier = Modifier.clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                        )
                    }
                }
            }
        }

        // Classroom teachers
        if (schoolInfo.classroomTeachers.isNotEmpty()) {
            item(key = "classroom_teachers") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        text = "Классный руководитель",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Spacer(Modifier.height(6.dp))
                    schoolInfo.classroomTeachers.forEach { ct ->
                        Text(
                            text = fullName(ct.lastName, ct.firstName, ct.middleName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Branches / buildings
        if (schoolInfo.branches.isNotEmpty()) {
            item(key = "branches_header") {
                Text(
                    text = "Корпуса (${schoolInfo.branches.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
            items(schoolInfo.branches) { branch ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = branch.name.ifBlank { "Корпус" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        val badge = when {
                            branch.isStudentBuilding -> "Ваш корпус"
                            branch.isMainBuilding -> "Главный"
                            else -> null
                        }
                        if (badge != null) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                    if (branch.address.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = branch.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }

        // Teachers expandable section (rendered directly as LazyColumn items to avoid nested LazyColumn crash)
        if (schoolInfo.teachers.isNotEmpty()) {
            item(key = "teachers_toggle") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(14.dp),
                    onClick = { teachersExpanded = !teachersExpanded }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.teachers)} (${schoolInfo.teachers.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Icon(
                            imageVector = if (teachersExpanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                            contentDescription = stringResource(R.string.expand),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            if (teachersExpanded) {
                items(schoolInfo.teachers) { teacher ->
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Text(
                            text = fullName(teacher.lastName, teacher.firstName, teacher.middleName),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        if (teacher.subjectNames.isNotEmpty()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = teacher.subjectNames.joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }
}
