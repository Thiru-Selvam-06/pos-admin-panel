package com.example.ui.screens.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.cloud.AuthEntryDestination
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudUserBusinessMembershipIndex
import com.example.data.cloud.PhoneNumberNormalizer
import com.example.data.model.StoreSettingsEntity
import com.example.ui.screens.account.CloudBusinessRegistrationDialog
import com.example.ui.splash.MarkOsBrandColors
import com.example.ui.splash.MarkOsLogoPaths
import com.example.ui.theme.PosLanguage
import com.example.ui.viewmodel.CloudConnectionViewModel

private val AuthIndigo = Color(0xFF4F46E5)
private val AuthDeepIndigo = Color(0xFF3730A3)
private val AuthCanvas = Color(0xFFF5F6FA)
private val AuthCardBg = Color(0xFFFFFFFF)
private val AuthPrimaryText = Color(0xFF161C2A)
private val AuthSecondaryText = Color(0xFF566277)
private val AuthMutedText = Color(0xFF6B778C)
private val AuthBorder = Color(0xFFE2E8F0)
private val AuthSoftIndigoBg = Color(0xFFEEF2FF)
private val AuthErrorBg = Color(0xFFFEF2F2)
private val AuthErrorBorder = Color(0xFFFECACA)
private val AuthErrorText = Color(0xFFB91C1C)
private val AuthSuccessBg = Color(0xFFECFDF5)
private val AuthSuccessText = Color(0xFF065F46)

/**
 * Top-level customer-facing authentication & post-auth workspace gate for Mark OS (Phase 4A).
 *
 * Covers:
 * - Welcome / Entry Screen (Create Account, Log In, Continue with Google, Local-Only mode)
 * - Phone Login Screen (+91 Indian mobile validation & real Firebase PhoneAuthProvider)
 * - Create Account Screen (Name + Mobile only; never forces business creation)
 * - 6-Digit OTP Verification Screen (auto-focus, paste support, resend cooldown, expired handling)
 * - Post-Auth Account Completion & Workspace Router
 */
@Composable
fun MarkOsAuthFlowHost(
    cloudUiState: CloudConnectionUiState,
    cloudViewModel: CloudConnectionViewModel,
    storeSettings: StoreSettingsEntity,
    onSelectLanguage: (String) -> Unit,
    onDarkStatusBarChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val activityContext = LocalContext.current
    var showTermsPrivacyDialog by remember { mutableStateOf(false) }

    val activeDestination = when {
        cloudUiState.authEntryDestination == AuthEntryDestination.OTP_VERIFICATION ->
            AuthEntryDestination.OTP_VERIFICATION
        cloudUiState.shouldShowPostAuthSetup ->
            AuthEntryDestination.POST_AUTH_SETUP
        else -> cloudUiState.authEntryDestination
    }

    LaunchedEffect(activeDestination) {
        onDarkStatusBarChanged(activeDestination == AuthEntryDestination.WELCOME)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AuthCanvas)
            .testTag("mark_os_auth_flow_host")
    ) {
        AnimatedContent(
            targetState = activeDestination,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "MarkOsAuthDestinationTransition",
            modifier = Modifier.fillMaxSize()
        ) { destination ->
            when (destination) {
                AuthEntryDestination.WELCOME -> {
                    MarkOsWelcomeAuthScreen(
                        selectedLanguageCode = storeSettings.languageCode,
                        isGoogleLoading = cloudUiState.isAuthLoading,
                        hadPreviousAuthenticatedSession = cloudUiState.hadPreviousAuthenticatedSessionOnDevice,
                        statusBanner = cloudUiState.statusMessage,
                        errorMessage = cloudUiState.lastError?.userMessage,
                        onSelectLanguage = onSelectLanguage,
                        onLogInWithMobile = {
                            cloudViewModel.navigateAuthDestination(AuthEntryDestination.PHONE_LOGIN)
                        },
                        onCreateAccount = {
                            cloudViewModel.navigateAuthDestination(AuthEntryDestination.CREATE_ACCOUNT)
                        },
                        onContinueWithGoogle = {
                            cloudViewModel.signInWithGoogle(activityContext)
                        },
                        onContinueLocalOnly = {
                            cloudViewModel.continueInLocalOnlyMode()
                        },
                        onOpenTermsPrivacy = { showTermsPrivacyDialog = true }
                    )
                }

                AuthEntryDestination.PHONE_LOGIN -> {
                    BackHandler {
                        cloudViewModel.navigateAuthDestination(AuthEntryDestination.WELCOME)
                    }
                    MarkOsPhoneLoginScreen(
                        cloudUiState = cloudUiState,
                        onPhoneChange = { cloudViewModel.updatePhoneAuthInput(it) },
                        onContinue = {
                            cloudViewModel.startPhoneVerification(
                                activityContext = activityContext,
                                rawPhoneInput = cloudUiState.phoneAuth.rawPhoneInput,
                                isCreateAccount = false
                            )
                        },
                        onContinueWithGoogle = {
                            cloudViewModel.signInWithGoogle(activityContext)
                        },
                        onNavigateCreateAccount = {
                            cloudViewModel.navigateAuthDestination(AuthEntryDestination.CREATE_ACCOUNT)
                        },
                        onBack = {
                            cloudViewModel.navigateAuthDestination(AuthEntryDestination.WELCOME)
                        },
                        onOpenTermsPrivacy = { showTermsPrivacyDialog = true }
                    )
                }

                AuthEntryDestination.CREATE_ACCOUNT -> {
                    BackHandler {
                        cloudViewModel.navigateAuthDestination(AuthEntryDestination.WELCOME)
                    }
                    MarkOsCreateAccountScreen(
                        cloudUiState = cloudUiState,
                        onNameChange = { cloudViewModel.updatePendingUserName(it) },
                        onPhoneChange = { cloudViewModel.updatePhoneAuthInput(it) },
                        onContinue = {
                            cloudViewModel.startPhoneVerification(
                                activityContext = activityContext,
                                rawPhoneInput = cloudUiState.phoneAuth.rawPhoneInput,
                                isCreateAccount = true,
                                userName = cloudUiState.phoneAuth.pendingUserName
                            )
                        },
                        onContinueWithGoogle = {
                            cloudViewModel.signInWithGoogle(activityContext)
                        },
                        onNavigateLogin = {
                            cloudViewModel.navigateAuthDestination(AuthEntryDestination.PHONE_LOGIN)
                        },
                        onBack = {
                            cloudViewModel.navigateAuthDestination(AuthEntryDestination.WELCOME)
                        },
                        onOpenTermsPrivacy = { showTermsPrivacyDialog = true }
                    )
                }

                AuthEntryDestination.OTP_VERIFICATION -> {
                    BackHandler {
                        cloudViewModel.changePhoneNumberFromOtp()
                    }
                    MarkOsOtpVerificationScreen(
                        cloudUiState = cloudUiState,
                        onVerifyOtp = { code -> cloudViewModel.verifyPhoneOtp(code) },
                        onResendOtp = { cloudViewModel.resendPhoneOtp(activityContext) },
                        onChangePhoneNumber = { cloudViewModel.changePhoneNumberFromOtp() }
                    )
                }

                AuthEntryDestination.POST_AUTH_SETUP -> {
                    BackHandler(enabled = true) {
                        // Prevent backing into OTP screen after successful sign-in
                    }
                    MarkOsPostAuthSetupScreen(
                        cloudUiState = cloudUiState,
                        storeSettings = storeSettings,
                        onSaveDisplayName = { name ->
                            cloudViewModel.completePostAuthProfile(
                                displayName = name,
                                preferredLanguageCode = storeSettings.languageCode
                            )
                        },
                        onOpenCreateBusiness = {
                            cloudViewModel.openBusinessRegistrationReview(storeSettings)
                        },
                        onSelectBusiness = { bizId ->
                            cloudViewModel.selectActiveBusiness(
                                businessId = bizId,
                                preferredLanguageCode = storeSettings.languageCode
                            )
                        },
                        onRefreshInvitesAndMemberships = {
                            if (cloudUiState.userProfileExistsOnServer == true &&
                                cloudUiState.authenticatedAccount?.hasPhoneProvider == true
                            ) {
                                cloudViewModel.refreshPendingInvitations()
                            } else {
                                cloudViewModel.verifyCloudDatabaseConnection(
                                    preferredLanguageCode = storeSettings.languageCode
                                )
                            }
                        },
                        onAcceptInvitation = { invitationId ->
                            cloudViewModel.acceptPendingInvitation(
                                invitationId = invitationId,
                                preferredLanguageCode = storeSettings.languageCode
                            )
                        },
                        onLinkPhoneForInvite = { rawPhone ->
                            cloudViewModel.startPhoneLinkingForInvite(
                                activityContext = activityContext,
                                rawPhoneInput = rawPhone
                            )
                        },
                        onContinueToWorkspace = {
                            cloudViewModel.enterWorkspaceFromPostAuthSetup()
                        },
                        onSignOut = {
                            cloudViewModel.performFullLogout()
                        }
                    )
                }
            }
        }

        // Reuse Phase 3 Atomic 4-Document Business Registration modal directly inside Post-Auth Setup
        if (cloudUiState.showBusinessRegistrationDialog && cloudUiState.businessRegistrationDraft != null) {
            CloudBusinessRegistrationDialog(
                initialDraft = cloudUiState.businessRegistrationDraft,
                onDismiss = { cloudViewModel.dismissBusinessRegistrationReview() },
                onConfirmRegister = { confirmedDraft ->
                    cloudViewModel.confirmRegisterBusiness(
                        draft = confirmedDraft,
                        preferredLanguageCode = storeSettings.languageCode
                    )
                }
            )
        }

        if (showTermsPrivacyDialog) {
            AuthTermsAndPrivacyDialog(onDismiss = { showTermsPrivacyDialog = false })
        }
    }
}

// =============================================================================
// 1. Welcome / Entry Screen
// =============================================================================
@Composable
private fun MarkOsWelcomeAuthScreen(
    selectedLanguageCode: String,
    isGoogleLoading: Boolean,
    hadPreviousAuthenticatedSession: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onSelectLanguage: (String) -> Unit,
    onLogInWithMobile: () -> Unit,
    onCreateAccount: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onContinueLocalOnly: () -> Unit,
    onOpenTermsPrivacy: () -> Unit
) {
    val currentLanguage = PosLanguage.fromCode(selectedLanguageCode)
    var languageMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthCanvas)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .testTag("auth_welcome_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Atmospheric Deep Indigo Hero Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(AuthDeepIndigo, AuthIndigo)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Language Selector Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { languageMenuExpanded = true }
                                .testTag("auth_language_selector")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = "Select Language",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = currentLanguage.nativeDisplayName,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = languageMenuExpanded,
                            onDismissRequest = { languageMenuExpanded = false },
                            modifier = Modifier.background(Color.White)
                        ) {
                            PosLanguage.entries.forEach { lang ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = lang.nativeDisplayName,
                                            fontWeight = if (lang == currentLanguage) FontWeight.Bold else FontWeight.Normal,
                                            color = if (lang == currentLanguage) AuthIndigo else AuthPrimaryText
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

                Spacer(modifier = Modifier.height(20.dp))

                // Approved Mark OS Geometric M Badge
                MarkOsBrandMarkBadge(
                    badgeSize = 76.dp,
                    markWidth = 42.dp,
                    containerColor = Color.White.copy(alpha = 0.14f),
                    borderColor = Color.White.copy(alpha = 0.25f),
                    markTint = MarkOsBrandColors.LogoWhite
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Mark OS",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Clarity. Control. Confidence.",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MarkOsBrandColors.Tagline
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Modern billing, inventory, and store management built for growing retail & food businesses.",
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = Color.White.copy(alpha = 0.86f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // Action Card Body
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!errorMessage.isNullOrBlank()) {
                AuthFeedbackBanner(message = errorMessage, isError = true)
            } else if (!statusBanner.isNullOrBlank()) {
                AuthFeedbackBanner(message = statusBanner, isError = false)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AuthCardBg,
                border = BorderStroke(1.dp, AuthBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Get started with your store account",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        ),
                        color = AuthPrimaryText
                    )
                    Text(
                        text = "Sign in to access your business across devices, or create a new account in seconds.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = AuthSecondaryText
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Primary CTA: Log In with Mobile
                    Button(
                        onClick = onLogInWithMobile,
                        enabled = !isGoogleLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_welcome_login_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthIndigo,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Log In with Mobile",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Secondary CTA: Create Account
                    OutlinedButton(
                        onClick = onCreateAccount,
                        enabled = !isGoogleLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_welcome_create_account_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, AuthIndigo.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Create Account",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AuthDeepIndigo
                        )
                    }

                    AuthOrDivider()

                    // Continue with Google
                    GoogleSignInButton(
                        isLoading = isGoogleLoading,
                        onClick = onContinueWithGoogle,
                        testTag = "auth_welcome_google_button"
                    )
                }
            }

            // Optional Offline Local-Only Mode (strictly isolated from signed-out cloud records)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AuthCardBg,
                border = BorderStroke(1.dp, AuthBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Local-Only Mode",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp
                                ),
                                color = AuthPrimaryText
                            )
                            Text(
                                text = if (hadPreviousAuthenticatedSession) {
                                    "Uses separate on-device storage only. Signed-out cloud businesses remain locked."
                                } else {
                                    "Try billing on this device without signing in. You can sign in anytime later."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                ),
                                color = AuthSecondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = onContinueLocalOnly,
                            enabled = !isGoogleLoading,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("auth_welcome_local_only_button")
                        ) {
                            Text(
                                text = "Continue",
                                fontWeight = FontWeight.SemiBold,
                                color = AuthIndigo
                            )
                        }
                    }
                }
            }

            AuthLegalFooter(onOpenTermsPrivacy = onOpenTermsPrivacy)
        }
    }
}

// =============================================================================
// 2. Phone Login Screen ("Welcome Back")
// =============================================================================
@Composable
private fun MarkOsPhoneLoginScreen(
    cloudUiState: CloudConnectionUiState,
    onPhoneChange: (String) -> Unit,
    onContinue: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onNavigateCreateAccount: () -> Unit,
    onBack: () -> Unit,
    onOpenTermsPrivacy: () -> Unit
) {
    val phoneState = cloudUiState.phoneAuth
    val isBusy = phoneState.isSendingOtp || cloudUiState.isAuthLoading
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .testTag("auth_phone_login_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AuthTopBar(onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MarkOsBrandMarkBadge(
                badgeSize = 56.dp,
                markWidth = 30.dp,
                containerColor = AuthIndigo,
                borderColor = AuthDeepIndigo,
                markTint = Color.White
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Welcome Back",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AuthPrimaryText
                )
                Text(
                    text = "Enter your mobile number to receive a 6-digit verification code and sign in.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = AuthSecondaryText
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AuthCardBg,
                border = BorderStroke(1.dp, AuthBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IndianMobileInputField(
                        value = phoneState.rawPhoneInput,
                        onValueChange = onPhoneChange,
                        enabled = !isBusy,
                        isError = phoneState.inlineError != null,
                        onDone = {
                            keyboardController?.hide()
                            onContinue()
                        },
                        testTag = "auth_login_phone_input"
                    )

                    val activeError = phoneState.inlineError ?: cloudUiState.lastError?.userMessage
                    AnimatedVisibility(visible = !activeError.isNullOrBlank()) {
                        activeError?.let { AuthFeedbackBanner(message = it, isError = true) }
                    }

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            onContinue()
                        },
                        enabled = !isBusy && phoneState.rawPhoneInput.filter(Char::isDigit).length >= 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_phone_continue_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthIndigo,
                            contentColor = Color.White
                        )
                    ) {
                        if (phoneState.isSendingOtp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Sending Code...", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Continue", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    AuthOrDivider()

                    GoogleSignInButton(
                        isLoading = cloudUiState.isAuthLoading,
                        onClick = onContinueWithGoogle,
                        testTag = "auth_phone_google_button"
                    )
                }
            }

            // Link to Create Account
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "New to Mark OS?",
                    fontSize = 14.sp,
                    color = AuthSecondaryText
                )
                TextButton(
                    onClick = onNavigateCreateAccount,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auth_login_to_create_link")
                ) {
                    Text(
                        text = "Create Account",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AuthIndigo
                    )
                }
            }

            AuthLegalFooter(onOpenTermsPrivacy = onOpenTermsPrivacy)
        }
    }
}

// =============================================================================
// 3. Create Account Screen (Name + Mobile Only — Never Forces Business Creation)
// =============================================================================
@Composable
private fun MarkOsCreateAccountScreen(
    cloudUiState: CloudConnectionUiState,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onContinue: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onNavigateLogin: () -> Unit,
    onBack: () -> Unit,
    onOpenTermsPrivacy: () -> Unit
) {
    val phoneState = cloudUiState.phoneAuth
    val isBusy = phoneState.isSendingOtp || cloudUiState.isAuthLoading
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .testTag("auth_create_account_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AuthTopBar(onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MarkOsBrandMarkBadge(
                badgeSize = 56.dp,
                markWidth = 30.dp,
                containerColor = AuthIndigo,
                borderColor = AuthDeepIndigo,
                markTint = Color.White
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Create Account",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AuthPrimaryText
                )
                Text(
                    text = "Enter your name and mobile number to get started. Business setup is optional — invited team members can join an existing store directly.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = AuthSecondaryText
                )
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AuthCardBg,
                border = BorderStroke(1.dp, AuthBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = phoneState.pendingUserName,
                        onValueChange = onNameChange,
                        enabled = !isBusy,
                        label = { Text("Your Full Name") },
                        placeholder = { Text("e.g. Aarav Sharma") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = "Full Name",
                                tint = AuthSecondaryText
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AuthIndigo,
                            unfocusedBorderColor = AuthBorder,
                            focusedLabelColor = AuthIndigo
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_create_name_input")
                    )

                    IndianMobileInputField(
                        value = phoneState.rawPhoneInput,
                        onValueChange = onPhoneChange,
                        enabled = !isBusy,
                        isError = phoneState.inlineError != null,
                        onDone = {
                            keyboardController?.hide()
                            onContinue()
                        },
                        testTag = "auth_create_phone_input"
                    )

                    val activeError = phoneState.inlineError ?: cloudUiState.lastError?.userMessage
                    AnimatedVisibility(visible = !activeError.isNullOrBlank()) {
                        activeError?.let { AuthFeedbackBanner(message = it, isError = true) }
                    }

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            onContinue()
                        },
                        enabled = !isBusy &&
                            phoneState.pendingUserName.trim().length >= 2 &&
                            phoneState.rawPhoneInput.filter(Char::isDigit).length >= 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_create_continue_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthIndigo,
                            contentColor = Color.White
                        )
                    ) {
                        if (phoneState.isSendingOtp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Sending Code...", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Send Verification Code", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    AuthOrDivider()

                    GoogleSignInButton(
                        isLoading = cloudUiState.isAuthLoading,
                        onClick = onContinueWithGoogle,
                        testTag = "auth_create_google_button"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already have an account?",
                    fontSize = 14.sp,
                    color = AuthSecondaryText
                )
                TextButton(
                    onClick = onNavigateLogin,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auth_create_to_login_link")
                ) {
                    Text(
                        text = "Log In",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = AuthIndigo
                    )
                }
            }

            AuthLegalFooter(onOpenTermsPrivacy = onOpenTermsPrivacy)
        }
    }
}

// =============================================================================
// 4. 6-Digit OTP Verification Screen (Auto-focus + Paste + Cooldown + Change)
// =============================================================================
@Composable
private fun MarkOsOtpVerificationScreen(
    cloudUiState: CloudConnectionUiState,
    onVerifyOtp: (String) -> Unit,
    onResendOtp: () -> Unit,
    onChangePhoneNumber: () -> Unit
) {
    val phoneState = cloudUiState.phoneAuth
    val formattedTarget = remember(phoneState.normalizedE164Phone) {
        phoneState.normalizedE164Phone?.let { PhoneNumberNormalizer.formatForDisplay(it) }
            ?: phoneState.rawPhoneInput
    }
    var otpValue by rememberSaveable(phoneState.verificationId) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val isBusy = phoneState.isVerifyingOtp || phoneState.isSendingOtp

    LaunchedEffect(phoneState.verificationId) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .testTag("auth_otp_verification_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AuthTopBar(onBack = onChangePhoneNumber)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            MarkOsBrandMarkBadge(
                badgeSize = 56.dp,
                markWidth = 30.dp,
                containerColor = AuthIndigo,
                borderColor = AuthDeepIndigo,
                markTint = Color.White
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Verify Mobile Number",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AuthPrimaryText
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Enter the 6-digit code sent to $formattedTarget",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = AuthSecondaryText,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                TextButton(
                    onClick = onChangePhoneNumber,
                    enabled = !isBusy,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auth_otp_change_number_button")
                ) {
                    Text(
                        text = "Change phone number",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AuthIndigo
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AuthCardBg,
                border = BorderStroke(1.dp, AuthBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // 6-Digit OTP Input Boxes with Paste & Auto-Focus Support
                    SixDigitOtpInputRow(
                        otpValue = otpValue,
                        onOtpValueChange = { updated ->
                            val clean = PhoneNumberNormalizer.sanitizeOtpInput(updated)
                            otpValue = clean
                            if (clean.length == 6 && !isBusy) {
                                keyboardController?.hide()
                                onVerifyOtp(clean)
                            }
                        },
                        enabled = !isBusy,
                        isError = phoneState.inlineError != null,
                        focusRequester = focusRequester
                    )

                    AnimatedVisibility(visible = !phoneState.inlineError.isNullOrBlank()) {
                        phoneState.inlineError?.let {
                            AuthFeedbackBanner(message = it, isError = true)
                        }
                    }

                    AnimatedVisibility(
                        visible = phoneState.inlineError.isNullOrBlank() && !phoneState.inlineInfo.isNullOrBlank()
                    ) {
                        phoneState.inlineInfo?.let {
                            AuthFeedbackBanner(message = it, isError = false)
                        }
                    }

                    Button(
                        onClick = {
                            keyboardController?.hide()
                            onVerifyOtp(otpValue)
                        },
                        enabled = !isBusy && otpValue.length == 6 && !phoneState.isSessionExpired,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_otp_verify_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthIndigo,
                            contentColor = Color.White
                        )
                    ) {
                        if (phoneState.isVerifyingOtp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Verifying...", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Verify & Continue", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Resend Code with Cooldown Timer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (phoneState.resendCooldownSeconds > 0 && !phoneState.isSessionExpired) {
                            Text(
                                text = "Resend code in ${phoneState.resendCooldownSeconds}s",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = AuthMutedText,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            TextButton(
                                onClick = {
                                    otpValue = ""
                                    onResendOtp()
                                },
                                enabled = phoneState.canResendOtp,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("auth_otp_resend_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = AuthIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (phoneState.isSessionExpired) "Send New Code" else "Resend Code",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AuthIndigo
                                )
                            }
                        }
                    }
                }
            }

            if (BuildConfig.DEBUG) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AuthSoftIndigoBg,
                    border = BorderStroke(1.dp, AuthIndigo.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = AuthDeepIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Development build: Test phone numbers and 6-digit codes configured in Firebase Console work immediately without SMS charges.",
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = AuthDeepIndigo
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// 5. Post-Auth Account Completion & Workspace Router
// =============================================================================
@Composable
private fun MarkOsPostAuthSetupScreen(
    cloudUiState: CloudConnectionUiState,
    storeSettings: StoreSettingsEntity,
    onSaveDisplayName: (String) -> Unit,
    onOpenCreateBusiness: () -> Unit,
    onSelectBusiness: (String) -> Unit,
    onRefreshInvitesAndMemberships: () -> Unit,
    onAcceptInvitation: (String) -> Unit,
    onLinkPhoneForInvite: (String) -> Unit,
    onContinueToWorkspace: () -> Unit,
    onSignOut: () -> Unit
) {
    val account = cloudUiState.authenticatedAccount
    val activeMemberships = cloudUiState.activeMemberships
    val pendingInvites = cloudUiState.pendingInvitations
    var linkPhoneInput by rememberSaveable(account?.uid) {
        mutableStateOf("")
    }
    var nameInput by rememberSaveable(account?.uid) {
        mutableStateOf(
            cloudUiState.userProfile?.displayName
                ?: cloudUiState.phoneAuth.pendingUserName.takeIf { it.isNotBlank() }
                ?: account?.displayName
                ?: ""
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .testTag("auth_post_setup_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MarkOsBrandMarkBadge(
                    badgeSize = 48.dp,
                    markWidth = 26.dp,
                    containerColor = AuthIndigo,
                    borderColor = AuthDeepIndigo,
                    markTint = Color.White
                )

                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("post_auth_sign_out_button")
                ) {
                    Text("Switch Account", color = AuthSecondaryText, fontWeight = FontWeight.SemiBold)
                }
            }

            account?.let {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AuthSuccessBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Verified Account",
                            tint = AuthSuccessText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Signed in as ${it.primaryIdentityLabel}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AuthSuccessText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when {
                // Loading initial server profile & memberships
                cloudUiState.isDatabaseOperationInProgress || cloudUiState.isLoadingBusinessContext -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = AuthCardBg,
                        border = BorderStroke(1.dp, AuthBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = AuthIndigo,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Preparing your Mark OS workspace...",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = AuthPrimaryText,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Checking your account profile and authorized business access.",
                                fontSize = 13.sp,
                                color = AuthSecondaryText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Step A: First-time user needs display name saved
                cloudUiState.needsProfileDisplayNameCompletion -> {
                    Text(
                        text = "Complete Your Profile",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AuthPrimaryText
                    )
                    Text(
                        text = "Tell us your name so your receipts, staff logs, and team invitations identify you clearly.",
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = AuthSecondaryText
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = AuthCardBg,
                        border = BorderStroke(1.dp, AuthBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it.take(80) },
                                label = { Text("Your Full Name *") },
                                placeholder = { Text("e.g. Priya Verma") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("post_auth_name_input")
                            )

                            cloudUiState.phoneAuth.inlineError?.let {
                                AuthFeedbackBanner(message = it, isError = true)
                            }

                            Button(
                                onClick = { onSaveDisplayName(nameInput) },
                                enabled = nameInput.trim().length >= 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("post_auth_save_name_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AuthIndigo)
                            ) {
                                Text("Save & Continue", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Step B: Returning user with multiple authorized businesses
                activeMemberships.size > 1 && cloudUiState.activeBusinessId == null -> {
                    Text(
                        text = "Choose Your Business",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AuthPrimaryText
                    )
                    Text(
                        text = "Select the business workspace you want to open on this device.",
                        fontSize = 14.sp,
                        color = AuthSecondaryText
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeMemberships.forEach { membership ->
                            PostAuthBusinessPickerCard(
                                membership = membership,
                                onClick = { onSelectBusiness(membership.businessId) }
                            )
                        }
                    }
                }

                // Step C: Verified user with 0 businesses yet (Staff Invitations OR Owner creation OR continue)
                else -> {
                    Text(
                        text = if (pendingInvites.isNotEmpty()) {
                            "Staff Invitation Found"
                        } else {
                            "Set Up Your Workspace"
                        },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AuthPrimaryText
                    )
                    Text(
                        text = if (pendingInvites.isNotEmpty()) {
                            "Accept a business invitation below to join immediately, or register your own business."
                        } else {
                            "Create your own business workspace or join a store you were invited to as staff."
                        },
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = AuthSecondaryText
                    )

                    cloudUiState.lastError?.let { err ->
                        AuthFeedbackBanner(message = err.userMessage, isError = true)
                    }
                    cloudUiState.teamAccessError?.let { err ->
                        AuthFeedbackBanner(message = err, isError = true)
                    }
                    cloudUiState.teamAccessFeedback?.let { msg ->
                        AuthFeedbackBanner(message = msg, isError = false)
                    }

                    // Pending Phone-Bound Staff Invitations (Accept atomically without losing own businesses)
                    if (pendingInvites.isNotEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_auth_pending_invitations_list")
                        ) {
                            pendingInvites.forEach { invite ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = AuthSoftIndigoBg,
                                    border = BorderStroke(1.5.dp, AuthIndigo),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pending_invite_card_${invite.invitationId}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = invite.businessDisplayName,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 16.sp,
                                                    color = AuthPrimaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val scopeDesc = if (invite.outletScope == "ALL_OUTLETS") {
                                                    "All Outlets"
                                                } else {
                                                    "${invite.assignedOutletIds.size} Assigned Outlet${if (invite.assignedOutletIds.size == 1) "" else "s"}"
                                                }
                                                Text(
                                                    text = "Invited as ${invite.invitedName} • $scopeDesc",
                                                    fontSize = 12.5.sp,
                                                    color = AuthSecondaryText
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = AuthIndigo
                                            ) {
                                                Text(
                                                    text = invite.role,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = { onAcceptInvitation(invite.invitationId) },
                                            enabled = !cloudUiState.isSubmittingTeamAction,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("accept_invite_button_${invite.invitationId}"),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = AuthIndigo)
                                        ) {
                                            if (cloudUiState.isSubmittingTeamAction) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.White
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Joining Business...", fontWeight = FontWeight.SemiBold)
                                            } else {
                                                Text("Accept & Join Business", fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Card 1: Create My Business
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AuthCardBg,
                        border = BorderStroke(1.2.dp, AuthIndigo.copy(alpha = 0.35f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AuthSoftIndigoBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddBusiness,
                                        contentDescription = null,
                                        tint = AuthIndigo,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "I'm a Business Owner",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                        color = AuthPrimaryText
                                    )
                                    Text(
                                        text = "Register your store to manage products, billing, reports, and staff.",
                                        fontSize = 12.5.sp,
                                        color = AuthSecondaryText
                                    )
                                }
                            }

                            Button(
                                onClick = onOpenCreateBusiness,
                                enabled = !cloudUiState.isRegisteringBusiness,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("post_auth_create_business_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AuthIndigo)
                            ) {
                                Text(
                                    text = if (storeSettings.storeName.isNotBlank()) {
                                        "Register \"${storeSettings.storeName}\""
                                    } else {
                                        "Register My Business"
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Card 2: Joining an existing store as staff (Phone-bound verification + invite check)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AuthCardBg,
                        border = BorderStroke(1.dp, AuthBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFF1F5F9)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Badge,
                                        contentDescription = null,
                                        tint = AuthPrimaryText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Joining a Store as Staff?",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.5.sp,
                                        color = AuthPrimaryText
                                    )
                                    Text(
                                        text = if (account?.hasPhoneProvider == true) {
                                            "Ask your store owner to invite ${PhoneNumberNormalizer.formatForDisplay(account.phoneNumber.orEmpty())}, then tap Check for Invitations."
                                        } else {
                                            "Staff invitations are matched strictly to a verified mobile number. Verify your mobile number below to see invites."
                                        },
                                        fontSize = 12.5.sp,
                                        color = AuthSecondaryText
                                    )
                                }
                            }

                            if (account?.hasPhoneProvider == true) {
                                OutlinedButton(
                                    onClick = onRefreshInvitesAndMemberships,
                                    enabled = !cloudUiState.isLoadingTeamAccess && !cloudUiState.isDatabaseOperationInProgress,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("post_auth_check_invites_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, AuthBorder)
                                ) {
                                    if (cloudUiState.isLoadingTeamAccess) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = AuthIndigo
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Checking Invitations...", color = AuthPrimaryText)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            tint = AuthPrimaryText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Check for Staff Invitations",
                                            color = AuthPrimaryText,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                IndianMobileInputField(
                                    value = linkPhoneInput,
                                    onValueChange = { linkPhoneInput = it },
                                    enabled = !cloudUiState.phoneAuth.isSendingOtp && !cloudUiState.phoneAuth.isVerifyingOtp,
                                    isError = cloudUiState.phoneAuth.inlineError != null,
                                    onDone = {
                                        if (linkPhoneInput.filter(Char::isDigit).length >= 10) {
                                            onLinkPhoneForInvite(linkPhoneInput)
                                        }
                                    },
                                    testTag = "post_auth_link_phone_input"
                                )
                                cloudUiState.phoneAuth.inlineError?.let { phoneErr ->
                                    AuthFeedbackBanner(message = phoneErr, isError = true)
                                }
                                OutlinedButton(
                                    onClick = { onLinkPhoneForInvite(linkPhoneInput) },
                                    enabled = !cloudUiState.phoneAuth.isSendingOtp &&
                                        linkPhoneInput.filter(Char::isDigit).length >= 10,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("post_auth_verify_phone_for_invites_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, AuthIndigo.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = if (cloudUiState.phoneAuth.isSendingOtp) {
                                            "Sending Code..."
                                        } else {
                                            "Verify Mobile Number to Check Invites"
                                        },
                                        color = AuthIndigo,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = onContinueToWorkspace,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("post_auth_skip_to_workspace_button")
                    ) {
                        Text(
                            text = "Continue to Workspace for Now",
                            fontWeight = FontWeight.SemiBold,
                            color = AuthSecondaryText
                        )
                    }
                }
            }
        }
    }
}

// =============================================================================
// Shared Brand & Input Components
// =============================================================================

@Composable
private fun MarkOsBrandMarkBadge(
    badgeSize: Dp,
    markWidth: Dp,
    containerColor: Color,
    borderColor: Color,
    markTint: Color
) {
    val bodyPath = remember { PathParser().parsePathString(MarkOsLogoPaths.BODY_PATH_DATA).toPath() }
    val notchPath = remember { PathParser().parsePathString(MarkOsLogoPaths.NOTCH_PATH_DATA).toPath() }

    Box(
        modifier = Modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(18.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        val markHeight = markWidth * (MarkOsLogoPaths.VIEWBOX_HEIGHT / MarkOsLogoPaths.VIEWBOX_WIDTH)
        Canvas(modifier = Modifier.size(width = markWidth, height = markHeight)) {
            val scaleX = size.width / MarkOsLogoPaths.VIEWBOX_WIDTH
            val scaleY = size.height / MarkOsLogoPaths.VIEWBOX_HEIGHT
            withTransform({ scale(scaleX, scaleY, pivot = Offset.Zero) }) {
                drawPath(path = bodyPath, color = markTint)
                drawPath(path = notchPath, color = markTint)
            }
        }
    }
}

@Composable
private fun AuthTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("auth_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = AuthPrimaryText
            )
        }
    }
}

@Composable
private fun IndianMobileInputField(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    isError: Boolean,
    onDone: () -> Unit,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Mobile Number",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = AuthPrimaryText
        )
        OutlinedTextField(
            value = value,
            onValueChange = { raw ->
                val cleaned = raw.filter { it.isDigit() || it == '+' || it == ' ' }.take(15)
                onValueChange(cleaned)
            },
            enabled = enabled,
            isError = isError,
            singleLine = true,
            placeholder = { Text("98765 43210", color = AuthMutedText) },
            leadingIcon = {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "+91",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = AuthPrimaryText
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(AuthBorder)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AuthIndigo,
                unfocusedBorderColor = AuthBorder,
                errorBorderColor = AuthErrorText
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun SixDigitOtpInputRow(
    otpValue: String,
    onOtpValueChange: (String) -> Unit,
    enabled: Boolean,
    isError: Boolean,
    focusRequester: FocusRequester
) {
    BasicTextField(
        value = otpValue,
        onValueChange = onOtpValueChange,
        enabled = enabled,
        singleLine = true,
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag("auth_otp_input"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(6) { index ->
                    val char = otpValue.getOrNull(index)?.toString().orEmpty()
                    val isFocusedSlot = enabled && (otpValue.length == index || (otpValue.length == 6 && index == 5))
                    val borderColor = when {
                        isError -> AuthErrorText
                        isFocusedSlot -> AuthIndigo
                        char.isNotEmpty() -> AuthDeepIndigo.copy(alpha = 0.55f)
                        else -> AuthBorder
                    }
                    val bgColor = when {
                        isError -> AuthErrorBg
                        isFocusedSlot -> AuthSoftIndigoBg
                        else -> AuthCanvas
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor)
                            .border(
                                width = if (isFocusedSlot || isError) 1.8.dp else 1.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = AuthPrimaryText
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun GoogleSignInButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AuthBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = AuthCardBg,
            contentColor = AuthPrimaryText
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = AuthIndigo
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("Connecting to Google...", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(AuthSoftIndigoBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "G",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = AuthIndigo
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Continue with Google",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = AuthPrimaryText
            )
        }
    }
}

@Composable
private fun AuthOrDivider() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = AuthBorder)
        Text(
            text = "OR",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = AuthMutedText
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = AuthBorder)
    }
}

@Composable
private fun AuthFeedbackBanner(
    message: String,
    isError: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) AuthErrorBg else AuthSoftIndigoBg,
        border = BorderStroke(1.dp, if (isError) AuthErrorBorder else AuthIndigo.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.Info,
                contentDescription = null,
                tint = if (isError) AuthErrorText else AuthDeepIndigo,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = if (isError) AuthErrorText else AuthDeepIndigo,
                fontWeight = if (isError) FontWeight.Medium else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun PostAuthBusinessPickerCard(
    membership: CloudUserBusinessMembershipIndex,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AuthCardBg,
        border = BorderStroke(1.dp, AuthBorder),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("post_auth_pick_business_${membership.businessId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AuthSoftIndigoBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Storefront,
                    contentDescription = null,
                    tint = AuthIndigo,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = membership.businessDisplayName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AuthPrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Role: ${membership.role}",
                    fontSize = 12.5.sp,
                    color = AuthSecondaryText
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open business",
                tint = AuthIndigo,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AuthLegalFooter(onOpenTermsPrivacy: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "By continuing, you agree to Mark OS",
            fontSize = 12.sp,
            color = AuthMutedText,
            textAlign = TextAlign.Center
        )
        TextButton(
            onClick = onOpenTermsPrivacy,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("auth_terms_privacy_button")
        ) {
            Text(
                text = "Terms of Service & Privacy Policy",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.Underline,
                color = AuthIndigo
            )
        }
    }
}

@Composable
private fun AuthTermsAndPrivacyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = AuthIndigo
            )
        },
        title = {
            Text(
                text = "Terms & Privacy Policy",
                fontWeight = FontWeight.Bold,
                color = AuthPrimaryText
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Your Business Data Belongs to You",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = AuthPrimaryText
                )
                Text(
                    text = "Mark OS stores your account identity securely and isolates each business workspace so other merchants and unauthorized staff can never view your sales, products, or customer records.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = AuthSecondaryText
                )
                Text(
                    text = "Verification & Security",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = AuthPrimaryText
                )
                Text(
                    text = "Your verified mobile number or Google account is used solely for secure sign-in, staff invitations, and cloud workspace access. Local records on your device are never uploaded without your explicit action.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = AuthSecondaryText
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AuthIndigo)
            ) {
                Text("Got It")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}
