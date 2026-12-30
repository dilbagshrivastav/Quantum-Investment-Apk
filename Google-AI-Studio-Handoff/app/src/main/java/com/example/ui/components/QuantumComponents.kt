package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuantumHeader(
    title: String,
    subtitle: String? = null,
    language: String = "en",
    currentTheme: String = "Navy",
    isDarkMode: Boolean = false,
    onToggleLanguage: () -> Unit,
    onSelectTheme: (String) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onLogout: () -> Unit,
    showLogout: Boolean = true
) {
    var showThemeMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth().statusBarsPadding(),
        color = MaterialTheme.colorScheme.primary,
        contentColor = Color.White,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "QI",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 16.sp
                    )
                }

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    if (!subtitle.isNull_Blank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = subtitle ?: "",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Theme Color Palette Switcher Menu
                Box {
                    IconButton(
                        onClick = { showThemeMenu = true },
                        modifier = Modifier.testTag("app_theme_color_picker")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Change App Theme Color",
                            tint = Color.White
                        )
                    }

                    DropdownMenu(
                        expanded = showThemeMenu,
                        onDismissRequest = { showThemeMenu = false }
                    ) {
                        Text(
                            text = if (language == "hi") "ऐप का रंग चुनें (App Color)" else "Select App Theme Color",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        HorizontalDivider()

                        DropdownMenuItem(
                            text = { Text("🔵 Royal Navy & Gold ${if (currentTheme == "Navy") "✓" else ""}") },
                            onClick = {
                                showThemeMenu = false
                                onSelectTheme("Navy")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("💙 Royal Blue & Cyan ${if (currentTheme == "RoyalBlue") "✓" else ""}") },
                            onClick = {
                                showThemeMenu = false
                                onSelectTheme("RoyalBlue")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("💚 Emerald & Mint ${if (currentTheme == "Emerald") "✓" else ""}") },
                            onClick = {
                                showThemeMenu = false
                                onSelectTheme("Emerald")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("💜 Royal Purple ${if (currentTheme == "Purple") "✓" else ""}") },
                            onClick = {
                                showThemeMenu = false
                                onSelectTheme("Purple")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("🧡 Sunset Amber ${if (currentTheme == "Sunset") "✓" else ""}") },
                            onClick = {
                                showThemeMenu = false
                                onSelectTheme("Sunset")
                            }
                        )
                    }
                }

                // Dark / Light Mode Toggle Button
                IconButton(
                    onClick = onToggleDarkMode,
                    modifier = Modifier.testTag("dark_mode_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Toggle Dark Mode",
                        tint = Color.White
                    )
                }

                // Language Toggle
                OutlinedButton(
                    onClick = onToggleLanguage,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White
                    ),
                    border = ButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(Color.White.copy(alpha = 0.6f))
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("lang_toggle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = "Language",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (language == "en") "हिंदी" else "EN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (showLogout) {
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Logout,
                            contentDescription = "Logout",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

private fun String?.isNull_Blank(): Boolean = this == null || this.isBlank()

@Composable
fun StatusBadge(status: String) {
    val (bgColor, textColor, icon) = when (status.lowercase()) {
        "paid", "completed" -> Triple(EmeraldPaid.copy(alpha = 0.15f), EmeraldPaid, "✅")
        "pending" -> Triple(AmberPending.copy(alpha = 0.15f), AmberPending, "⏳")
        "unpaid" -> Triple(RedUnpaid.copy(alpha = 0.15f), RedUnpaid, "❌")
        else -> Triple(Color.Gray.copy(alpha = 0.15f), Color.DarkGray, "🔵")
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = icon, fontSize = 12.sp)
            Text(
                text = status,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ProgressBarWithPercentage(
    paidMonths: Int,
    totalMonths: Int = 24,
    modifier: Modifier = Modifier
) {
    val percentage = ((paidMonths.toFloat() / totalMonths.toFloat()) * 100).toInt()
    val textBlocks = "█".repeat(paidMonths) + "░".repeat(totalMonths - paidMonths)

    Column(modifier = modifier.animateContentSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$paidMonths / $totalMonths Months",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NavyPrimary
            )
            Text(
                text = "$percentage% Complete",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = GoldAccent
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Visual linear progress indicator
        LinearProgressIndicator(
            progress = { paidMonths.toFloat() / totalMonths.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp)),
            color = if (percentage == 100) EmeraldPaid else GoldAccent,
            trackColor = NavyPrimary.copy(alpha = 0.1f)
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Visual ASCII progress bar requested in spec: "████████░░░░░░░░ 33% Complete"
        Text(
            text = "$textBlocks  $percentage%",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val designStyle = LocalQuantumDesignStyle.current
    val cardShape = when (designStyle) {
        "Glassmorphism" -> RoundedCornerShape(26.dp)
        "Liquid Clay" -> RoundedCornerShape(34.dp)
        "Neumorphism" -> RoundedCornerShape(20.dp)
        "Claymorphism" -> RoundedCornerShape(30.dp)
        "Maximalism" -> RoundedCornerShape(10.dp)
        "Spatial UI" -> RoundedCornerShape(32.dp)
        else -> RoundedCornerShape(22.dp)
    }
    val cardModifier = modifier.heightIn(min = 94.dp).quantumSurfaceModifier()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Card(
        modifier = cardModifier,
        colors = CardDefaults.cardColors(containerColor = if (designStyle == "Glassmorphism") MaterialTheme.colorScheme.surface.copy(alpha = 0.82f) else MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = when (designStyle) { "Neumorphism" -> 0.dp; "Claymorphism" -> 8.dp; "Maximalism" -> 4.dp; else -> 2.dp }),
        shape = cardShape,
        border = BorderStroke(if (designStyle == "Maximalism") 2.dp else 1.dp, if (designStyle == "Maximalism") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.11f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 21.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onClick != null) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
            }
        }
    }
}
