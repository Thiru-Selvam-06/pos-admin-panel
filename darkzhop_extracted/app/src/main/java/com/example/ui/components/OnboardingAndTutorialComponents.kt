package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.PosLanguage
import com.example.ui.theme.PosLocalizationRepository

private val PosIndigoPrimary = Color(0xFF4338CA)
private val PosIndigoLight = Color(0xFFEEF2FF)
private val PosDarkNavy = Color(0xFF1E1B4B)

/**
 * Matches Image Screen 1 ("Welcome to Your POS") from the attached Master Update Plan design reference:
 * - Bold "Welcome to Your POS" heading
 * - Storefront + POS register vector illustration with soft lavender backdrop
 * - Subtitle "Let's set up your store and get started in a few simple steps."
 * - Language selector row ("Language" + dropdown with 6 languages)
 * - Primary button: "▶ Start Tutorial"
 * - Secondary text link: "Skip & Add First Product"
 * - 4 pagination dots at the bottom
 * - Zero login or OTP barriers.
 */
@Composable
fun WelcomeOnboardingDialog(
    selectedLanguageCode: String,
    onSelectLanguage: (String) -> Unit,
    onStartTutorial: () -> Unit,
    onSkipAndAddFirstProduct: () -> Unit,
    onSignInExistingMerchant: (() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = { /* Guided choice required on first launch */ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        WelcomeOnboardingContent(
            selectedLanguageCode = selectedLanguageCode,
            onSelectLanguage = onSelectLanguage,
            onStartTutorial = onStartTutorial,
            onSkipAndAddFirstProduct = onSkipAndAddFirstProduct,
            onSignInExistingMerchant = onSignInExistingMerchant
        )
    }
}

@Composable
fun WelcomeOnboardingContent(
    selectedLanguageCode: String,
    onSelectLanguage: (String) -> Unit,
    onStartTutorial: () -> Unit,
    onSkipAndAddFirstProduct: () -> Unit,
    modifier: Modifier = Modifier,
    onSignInExistingMerchant: (() -> Unit)? = null
) {
    val strings = remember(selectedLanguageCode) {
        PosLocalizationRepository.getStrings(selectedLanguageCode)
    }
    var languageMenuExpanded by remember { mutableStateOf(false) }
    val currentLanguage = PosLanguage.fromCode(selectedLanguageCode)

    BackHandler(enabled = true) {
        /* Guided choice required on first launch */
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("welcome_onboarding_screen"),
        color = Color(0xFFF8FAFC)
    ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                // Top Heading
                Text(
                    text = strings.welcomeTitle,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PosDarkNavy,
                    textAlign = TextAlign.Center
                )

                // Storefront & POS Terminal Illustration matching Image Screen 1
                WelcomeStoreIllustration(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(vertical = 8.dp)
                )

                // Subtitle
                Text(
                    text = strings.welcomeSubtitle,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = Color(0xFF334155),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                // Language Selection Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.languageLabel,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PosDarkNavy
                    )

                    Box {
                        OutlinedCard(
                            modifier = Modifier
                                .width(190.dp)
                                .clickable { languageMenuExpanded = true }
                                .testTag("welcome_language_selector"),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = currentLanguage.nativeDisplayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF1E293B),
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Select Language",
                                    tint = Color(0xFF64748B)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = languageMenuExpanded,
                            onDismissRequest = { languageMenuExpanded = false },
                            modifier = Modifier
                                .width(210.dp)
                                .background(Color.White)
                        ) {
                            PosLanguage.entries.forEach { lang ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = lang.nativeDisplayName,
                                            fontWeight = if (lang == currentLanguage) FontWeight.Bold else FontWeight.Normal,
                                            color = if (lang == currentLanguage) PosIndigoPrimary else Color(0xFF1E293B)
                                        )
                                    },
                                    onClick = {
                                        onSelectLanguage(lang.code)
                                        languageMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Actions & Pagination Dots
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = onStartTutorial,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_tutorial_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PosIndigoPrimary,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.startTutorial,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    TextButton(
                        onClick = onSkipAndAddFirstProduct,
                        modifier = Modifier.testTag("skip_and_add_product_button")
                    ) {
                        Text(
                            text = strings.skipAndAddProduct,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PosIndigoPrimary
                        )
                    }

                    if (onSignInExistingMerchant != null) {
                        TextButton(
                            onClick = onSignInExistingMerchant,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_cloud_signin_button")
                        ) {
                            Text(
                                text = "Existing merchant? Sign in to Mark OS Cloud",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4 Pagination Dots matching Image Screen 1
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(PosIndigoPrimary)
                        )
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFCBD5E1))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeStoreIllustration(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft Lavender Cloud Backdrop
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE0E7FF), Color(0xFFEDE9FE))
                ),
                topLeft = Offset(w * 0.06f, h * 0.1f),
                size = Size(w * 0.88f, h * 0.8f),
                cornerRadius = CornerRadius(64f, 64f)
            )

            // Storefront Building Body
            val storeLeft = w * 0.22f
            val storeTop = h * 0.25f
            val storeWidth = w * 0.56f
            val storeHeight = h * 0.55f

            drawRoundRect(
                color = Color(0xFFC7D2FE),
                topLeft = Offset(storeLeft, storeTop),
                size = Size(storeWidth, storeHeight),
                cornerRadius = CornerRadius(18f, 18f)
            )

            // Store Window
            drawRoundRect(
                color = Color(0xFF6366F1),
                topLeft = Offset(storeLeft + storeWidth * 0.1f, storeTop + storeHeight * 0.22f),
                size = Size(storeWidth * 0.8f, storeHeight * 0.58f),
                cornerRadius = CornerRadius(12f, 12f)
            )

            // Striped Red/Coral & White Awning (matching Image Screen 1)
            val awningTop = storeTop - h * 0.04f
            val awningHeight = h * 0.16f
            val stripeCount = 6
            val stripeWidth = (storeWidth + w * 0.06f) / stripeCount
            val awningStartLeft = storeLeft - w * 0.03f

            for (i in 0 until stripeCount) {
                val stripeColor = if (i % 2 == 0) Color(0xFFF87171) else Color(0xFFFFF1F2)
                drawRoundRect(
                    color = stripeColor,
                    topLeft = Offset(awningStartLeft + i * stripeWidth, awningTop),
                    size = Size(stripeWidth, awningHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }

            // Counter Base
            drawRoundRect(
                color = Color(0xFF4338CA),
                topLeft = Offset(w * 0.16f, h * 0.76f),
                size = Size(w * 0.68f, h * 0.09f),
                cornerRadius = CornerRadius(14f, 14f)
            )

            // POS Terminal Monitor & Receipt Paper on the Right
            val posLeft = w * 0.44f
            val posTop = h * 0.46f
            // White Receipt Paper sticking out top
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(posLeft + w * 0.05f, posTop - h * 0.11f),
                size = Size(w * 0.12f, h * 0.14f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            // POS Screen
            drawRoundRect(
                color = Color(0xFF312E81),
                topLeft = Offset(posLeft, posTop),
                size = Size(w * 0.24f, h * 0.22f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            // POS Display Inner
            drawRoundRect(
                color = Color(0xFF818CF8),
                topLeft = Offset(posLeft + w * 0.03f, posTop + h * 0.03f),
                size = Size(w * 0.18f, h * 0.09f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            // Cash Drawer Base under POS
            drawRoundRect(
                color = Color(0xFF1E1B4B),
                topLeft = Offset(posLeft - w * 0.03f, posTop + h * 0.21f),
                size = Size(w * 0.30f, h * 0.09f),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }
    }
}

data class TutorialStepSpec(
    val stepNumber: Int,
    val title: String,
    val description: String,
    val targetLabel: String,
    val icon: ImageVector
)

/**
 * Matches Image Screen 2 ("Step 1 of 5: Add Product") contextual coach-mark overlay:
 * - Highlights the target action tile in a glowing indigo-bordered card
 * - Draws an upward pointer arrow from the white floating coach-mark card
 * - Shows "Step X of 5", bold title, clear explanation, "Skip" and "Next" buttons
 * - Never triggers during active billing/checkout/payment/printing.
 */
@Composable
fun GuidedTutorialOverlay(
    visible: Boolean,
    currentStep: Int,
    languageCode: String,
    onPreviousStep: () -> Unit = {},
    onNextStep: () -> Unit,
    onSkipTutorial: () -> Unit,
    onAddFirstProductRequested: () -> Unit
) {
    val strings = remember(languageCode) {
        PosLocalizationRepository.getStrings(languageCode)
    }

    val steps = remember(strings) {
        listOf(
            TutorialStepSpec(
                stepNumber = 1,
                title = strings.tutorialStep1Title,
                description = strings.tutorialStep1Desc,
                targetLabel = strings.addProduct,
                icon = Icons.Outlined.Inventory2
            ),
            TutorialStepSpec(
                stepNumber = 2,
                title = strings.tutorialStep2Title,
                description = strings.tutorialStep2Desc,
                targetLabel = strings.navBilling,
                icon = Icons.Outlined.ShoppingCart
            ),
            TutorialStepSpec(
                stepNumber = 3,
                title = strings.tutorialStep3Title,
                description = strings.tutorialStep3Desc,
                targetLabel = strings.navProducts,
                icon = Icons.Outlined.Inventory2
            ),
            TutorialStepSpec(
                stepNumber = 4,
                title = strings.tutorialStep4Title,
                description = strings.tutorialStep4Desc,
                targetLabel = strings.navReports,
                icon = Icons.Outlined.PointOfSale
            ),
            TutorialStepSpec(
                stepNumber = 5,
                title = strings.tutorialStep5Title,
                description = strings.tutorialStep5Desc,
                targetLabel = strings.printerHubTitle,
                icon = Icons.Outlined.Print
            )
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val activeSpec = steps.getOrElse((currentStep - 1).coerceIn(0, steps.lastIndex)) { steps.first() }
        val isLastStep = activeSpec.stepNumber >= steps.size

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB80F172A))
                .clickable(enabled = true, onClick = {}) // Intercept background clicks safely
                .testTag("guided_tutorial_overlay")
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 560.dp)
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(44.dp))

                // Spotlight Row matching Image Screen 2 (Dimmed Billing tile on left, Glowing Add Product tile on right)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dimmed Context Tile
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ShoppingCart,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.45f),
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.navBilling,
                                color = Color.White.copy(alpha = 0.5f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // Highlighted Target Tile with Glowing Indigo Border (Matches Image Screen 2)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                            .shadow(
                                elevation = 20.dp,
                                shape = RoundedCornerShape(18.dp),
                                ambientColor = Color(0xFF6366F1),
                                spotColor = Color(0xFF6366F1)
                            )
                            .border(
                                width = 2.5.dp,
                                color = Color(0xFF6366F1),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                if (activeSpec.stepNumber == 1) {
                                    onAddFirstProductRequested()
                                } else {
                                    onNextStep()
                                }
                            }
                            .testTag("tutorial_spotlight_target"),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = activeSpec.icon,
                                contentDescription = activeSpec.targetLabel,
                                tint = PosIndigoPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = activeSpec.targetLabel,
                                color = PosDarkNavy,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Curved Upward Pointer Arrow from Coach-Mark Card to Highlighted Tile
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    val startX = size.width * 0.55f
                    val startY = size.height
                    val endX = size.width * 0.72f
                    val endY = 6f

                    val path = Path().apply {
                        moveTo(startX, startY)
                        quadraticTo(
                            size.width * 0.68f,
                            size.height * 0.65f,
                            endX,
                            endY
                        )
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                    // Arrowhead
                    val arrowHead = Path().apply {
                        moveTo(endX - 14f, endY + 14f)
                        lineTo(endX, endY)
                        lineTo(endX + 12f, endY + 16f)
                    }
                    drawPath(
                        path = arrowHead,
                        color = Color.White,
                        style = Stroke(width = 6f, cap = StrokeCap.Round)
                    )
                }

                // Floating White Coach-Mark Card matching Image Screen 2
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(22.dp),
                            ambientColor = PosIndigoPrimary,
                            spotColor = PosIndigoPrimary
                        )
                        .border(
                            width = 1.5.dp,
                            color = Color(0xFFC7D2FE),
                            shape = RoundedCornerShape(22.dp)
                        ),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.stepOfFormat.format(activeSpec.stepNumber, steps.size),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosIndigoPrimary
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = activeSpec.title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PosDarkNavy,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = activeSpec.description,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = Color(0xFF334155),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = onSkipTutorial,
                                    modifier = Modifier.testTag("tutorial_skip_button")
                                ) {
                                    Text(
                                        text = strings.skip,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF64748B)
                                    )
                                }
                                if (activeSpec.stepNumber > 1) {
                                    TextButton(
                                        onClick = onPreviousStep,
                                        modifier = Modifier.testTag("tutorial_back_button")
                                    ) {
                                        Text(
                                            text = strings.back,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PosDarkNavy
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onNextStep,
                                modifier = Modifier
                                    .height(42.dp)
                                    .widthIn(min = 104.dp)
                                    .testTag("tutorial_next_button"),
                                shape = RoundedCornerShape(21.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PosIndigoPrimary,
                                    contentColor = Color.White
                                )
                            ) {
                                Text(
                                    text = if (isLastStep) strings.done else strings.next,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * POS-011: Complete 9-section offline Read Instructions library for store owners & cashiers.
 * Accessible from Account -> Help & Tutorials without creating any dummy records.
 */
data class PosGuideSection(
    val id: String,
    val number: Int,
    val title: String,
    val summary: String,
    val steps: List<String>
)

object PosGuideContent {
    val sections: List<PosGuideSection> = listOf(
        PosGuideSection(
            id = "getting_started",
            number = 1,
            title = "Getting Started & Store Setup",
            summary = "Configure store details, language, currency, and tax rules.",
            steps = listOf(
                "Open Account -> Store Settings to enter your real Store Name, Address, Phone, and optional GSTIN.",
                "Choose your preferred app UI language (English, Tamil, Hindi, Malayalam, Telugu, or Kannada).",
                "Set your Receipt Print Language independently if you want receipts printed in English while using regional UI.",
                "Fresh installs start clean with zero fake products or bills — add your own items to begin."
            )
        ),
        PosGuideSection(
            id = "billing_checkout",
            number = 2,
            title = "Fast Billing, Manual Quantity & Barcode Scanning",
            summary = "Scan barcodes once per presentation, type bulk quantities, and calculate exact change.",
            steps = listOf(
                "Tap any product card in Billing to add 1 unit, or tap the quantity number directly to enter exact quantities (e.g., 25) via keypad.",
                "Use the Barcode button for live camera scanning: holding a barcode steady adds it only once; remove it briefly or scan a different item for the next add.",
                "Enter 0 in the manual quantity dialog to cleanly remove an item from the cart.",
                "For Cash payments, enter Cash Received to see exact Change Due. Underpayments are automatically blocked until full cash is tendered or split payment is chosen."
            )
        ),
        PosGuideSection(
            id = "catalog_photos",
            number = 3,
            title = "Product Catalogue & Durable Photos",
            summary = "Add products with barcodes, pricing, stock, and camera/gallery photos.",
            steps = listOf(
                "Go to Catalogue -> Add Product to create items with name, SKU, barcode, selling price, purchase cost, and opening stock.",
                "Tap the Photo box to capture via Camera or select via Android Photo Picker (Gallery). Photos are orientation-corrected and saved permanently inside app storage.",
                "Use Deactivate Product instead of hard delete to hide discontinued products while keeping all past invoices accurate."
            )
        ),
        PosGuideSection(
            id = "inventory_costing",
            number = 4,
            title = "Inventory & Moving Weighted-Average Costing",
            summary = "Track real purchase costs, margins, and restockable vs damaged returns.",
            steps = listOf(
                "When recording stock purchases at a new cost, the app automatically recalculates Moving Weighted-Average Cost.",
                "By default (MANUAL pricing policy), your Selling Price is NEVER overwritten when purchase costs change.",
                "Restockable customer returns restore stock and update weighted-average cost; damaged returns are logged as wastage without inflating sellable stock.",
                "Purchase returns to suppliers record a Debit Note and adjust inventory value accurately."
            )
        ),
        PosGuideSection(
            id = "customers_loyalty",
            number = 5,
            title = "Customers, Credit (Khata) & Loyalty Points",
            summary = "Manage regular customers, credit ledgers, and settled-bill loyalty points.",
            steps = listOf(
                "Configure loyalty earning and redemption rules in Account -> Loyalty Program.",
                "Link a customer during billing or enroll a new customer in one tap.",
                "Loyalty points are automatically awarded on fully settled bills and reversed automatically if a bill is refunded or voided.",
                "Unpaid Credit/Khata bills do not award loyalty points until settled."
            )
        ),
        PosGuideSection(
            id = "staff_payroll",
            number = 6,
            title = "Staff Management, Attendance & Payroll",
            summary = "Manage staff profiles, clock-in/clock-out, and salary linkage.",
            steps = listOf(
                "Add team members in Account -> Manage Staff with roles (Owner, Manager, Cashier).",
                "Track daily check-ins, check-outs, and sales handled per staff member inside Reports -> Staff Report.",
                "Record salary payouts and advances linked directly to Expenses -> Staff Payment."
            )
        ),
        PosGuideSection(
            id = "reports_profit",
            number = 7,
            title = "Business Reports, Discounts & Returns",
            summary = "Audit daily revenue, net profit, discounts, refunds, voids, and deactivated SKUs.",
            steps = listOf(
                "Open Reports to view real-time Sales, Stock, Profit & Loss, GST, Payment Methods, and Credit summaries.",
                "Discounts Summary separates item-level and bill-level discounts from active bills.",
                "Refunds & Voided Bills keeps customer returns (REFUNDED) distinct from cancelled bills (VOIDED).",
                "Return Report tracks both customer Credit Notes, supplier Debit Notes, and archived/deactivated products."
            )
        ),
        PosGuideSection(
            id = "printer_drawer",
            number = 8,
            title = "Thermal Printer (58mm/80mm) & RJ11 Cash Drawer",
            summary = "Pair, connect, test print, and reconcile daily cash sessions.",
            steps = listOf(
                "Open Account -> Printer Customization to view paired Bluetooth printers or tap Scan Nearby to discover printers.",
                "Status only displays CONNECTED when an active Bluetooth RFCOMM socket is verified open.",
                "Choose 58mm or 80mm paper width, run Test Print, and toggle Auto-Print or Auto-Kick RJ11 Cash Drawer.",
                "Open Account -> Cash Drawer & Session to record Opening Float, Cash Deposits, Safe Drops, and end-of-day variance reconciliation."
            )
        ),
        PosGuideSection(
            id = "backup_safety",
            number = 9,
            title = "Encrypted Local Backup & Data Safety",
            summary = "Create AES-256-GCM encrypted backups and restore safely.",
            steps = listOf(
                "All store data is persisted offline in the local Room SQLite database with non-destructive schema migrations.",
                "Open Account -> Help & Tutorials -> Backup to create an AES-256-GCM encrypted backup using a passphrase (minimum 8 characters).",
                "Backups are saved locally (retaining up to 14 recent local snapshots) and can be exported/shared to external storage.",
                "Restoring validates the passphrase and schema BEFORE modifying live data; an invalid passphrase or corrupted file never touches your store database."
            )
        )
    )
}

