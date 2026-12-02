package com.example.ui.screens

import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import android.view.autofill.AutofillManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.autofill(
    autofillTypes: List<AutofillType>,
    onFill: (String) -> Unit,
): Modifier = composed {
    val autofill = LocalAutofill.current
    val autofillNode = remember(autofillTypes, onFill) {
        AutofillNode(
            autofillTypes = autofillTypes,
            onFill = onFill
        )
    }
    val autofillTree = LocalAutofillTree.current
    DisposableEffect(autofillNode) {
        autofillTree += autofillNode
        onDispose {
            autofillTree.children.remove(autofillNode.id)
        }
    }
    this
        .onGloballyPositioned {
            autofillNode.boundingBox = it.boundsInWindow()
        }
        .onFocusChanged { focusState ->
            autofill?.let {
                if (focusState.isFocused) {
                    it.requestAutofillForNode(autofillNode)
                } else {
                    it.cancelAutofillForNode(autofillNode)
                }
            }
        }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun AuthScreen(
    viewModel: CampusFlowViewModel,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val autofillManager = remember(context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.getSystemService(AutofillManager::class.java)
        } else null
    }
    val isFirebaseInitialized by viewModel.isFirebaseInitialized.collectAsState()
    val subscriptionPlans by viewModel.subscriptionPlans.collectAsState()
    val prefs = remember(context) { context.getSharedPreferences("campusflow_auth_prefs", android.content.Context.MODE_PRIVATE) }
    var rememberMe by remember { mutableStateOf(prefs.getBoolean("remember_me", true)) }
    var email by remember { mutableStateOf(if (rememberMe) prefs.getString("remembered_email", "") ?: "" else "") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    
    // Auth Tab: 0 = Sign In, 1 = Create Account
    var activeTab by remember { mutableStateOf(0) }
    
    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }
    
    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var showGoogleChooser by remember { mutableStateOf(false) }
    var verifiedGoogleEmail by remember { mutableStateOf<String?>(null) }
    var showPasswordCreationModal by remember { mutableStateOf(false) }
    var rateLimitSeconds by remember { mutableStateOf(0) }

    LaunchedEffect(rateLimitSeconds) {
        if (rateLimitSeconds > 0) {
            delay(1000)
            rateLimitSeconds -= 1
        }
    }

    val scope = rememberCoroutineScope()
    val legacyGoogleClient = remember(context) {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(com.example.R.string.default_web_client_id))
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, options)
    }
    val legacyGoogleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    .getResult(ApiException::class.java)
                val token = account.idToken
                if (token.isNullOrBlank()) {
                    errorMessage = "Google did not return an ID token. Check the app's OAuth configuration."
                } else {
                    isGoogleLoading = true
                    scope.launch {
                        try {
                            when (val authResult = viewModel.loginWithGoogle(token)) {
                                is com.example.ui.viewmodel.AuthResult.Success -> {
                                    successMessage = "Signed in with Google as ${authResult.email}!"
                                }
                                is com.example.ui.viewmodel.AuthResult.Error -> errorMessage = authResult.message
                            }
                        } finally {
                            isGoogleLoading = false
                        }
                    }
                }
            } catch (e: ApiException) {
                errorMessage = when (e.statusCode) {
                    10 -> "Google OAuth configuration is invalid. The Android app SHA-1/SHA-256 must be registered in Firebase."
                    else -> "Google account selection failed (code ${e.statusCode}). Please try again."
                }
            }
        } else {
            isGoogleLoading = false
            errorMessage = "Google sign-in was cancelled."
        }
    }

    // Secure Google sign-in: Credential Manager first, then the device account picker if no credential is surfaced.
    val triggerGoogleSignInFlow = {
        if (!isLoading && !isGoogleLoading) {
            isGoogleLoading = true
            errorMessage = ""
            successMessage = ""

            scope.launch {
                try {
                    val clientId = context.getString(com.example.R.string.default_web_client_id)
                    val googleOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val request = GetCredentialRequest.Builder()
                        .addCredentialOption(googleOption)
                        .build()
                    val credentialManager = CredentialManager.create(context)
                    val credentialResult = credentialManager.getCredential(context, request)
                    val credential = credentialResult.credential

                    if (credential is CustomCredential &&
                        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                        val authResult = viewModel.loginWithGoogle(googleCredential.idToken)
                        if (authResult is com.example.ui.viewmodel.AuthResult.Success) {
                            com.example.ui.components.PremiumFeedback.playChime(
                                context, com.example.ui.components.ChimeType.SUCCESS
                            )
                            com.example.ui.components.AppleHapticFeedback.notification(
                                context, com.example.ui.components.HapticNotification.SUCCESS
                            )
                            successMessage = "Signed in with Google as ${authResult.email}!"
                        } else {
                            errorMessage = (authResult as com.example.ui.viewmodel.AuthResult.Error).message
                        }
                    } else {
                        errorMessage = "Google returned an unsupported sign-in credential. Please try again."
                    }
                } catch (e: GetCredentialException) {
                    android.util.Log.e("AuthScreen", "Google Credential Manager sign-in failed", e)
                    if (e is androidx.credentials.exceptions.NoCredentialException) {
                        // Explicit Google chooser is used when no saved credential is available.
                        try {
                            val chooserOption = GetSignInWithGoogleOption.Builder(
                                context.getString(com.example.R.string.default_web_client_id)
                            ).build()
                            val chooserRequest = GetCredentialRequest.Builder()
                                .addCredentialOption(chooserOption)
                                .build()
                            val chooserResult = CredentialManager.create(context)
                                .getCredential(context, chooserRequest)
                            val chooserCredential = chooserResult.credential
                            if (chooserCredential is CustomCredential &&
                                chooserCredential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            ) {
                                val googleCredential = GoogleIdTokenCredential.createFrom(chooserCredential.data)
                                when (val authResult = viewModel.loginWithGoogle(googleCredential.idToken)) {
                                    is com.example.ui.viewmodel.AuthResult.Success -> {
                                        successMessage = "Signed in with Google as ${authResult.email}!"
                                        errorMessage = ""
                                    }
                                    is com.example.ui.viewmodel.AuthResult.Error -> errorMessage = authResult.message
                                }
                            } else {
                                errorMessage = "Google account was selected, but Google did not return a valid sign-in token. Check Firebase Google provider and OAuth client configuration."
                            }
                        } catch (chooserError: Exception) {
                            android.util.Log.e("AuthScreen", "Credential Manager Google chooser failed; trying Google Play services fallback", chooserError)
                            // Some devices return Account reauth failed / status 16 from Credential Manager.
                            // Fall back to the already-configured GoogleSignIn client, which requests
                            // the same server client ID and returns an ID token for Firebase Auth.
                            try {
                                legacyGoogleLauncher.launch(legacyGoogleClient.signInIntent)
                            } catch (fallbackError: Exception) {
                                android.util.Log.e("AuthScreen", "Legacy Google sign-in fallback could not launch", fallbackError)
                                errorMessage = "Google sign-in could not start. Please update Google Play services and try again."
                                isGoogleLoading = false
                            }
                        }
                    } else {
                        when (e) {
                            is androidx.credentials.exceptions.GetCredentialCancellationException -> {
                                errorMessage = "Google sign-in was cancelled."
                                isGoogleLoading = false
                            }
                            else -> {
                                android.util.Log.w("AuthScreen", "Credential Manager failed; trying Google Play services fallback", e)
                                try {
                                    legacyGoogleLauncher.launch(legacyGoogleClient.signInIntent)
                                } catch (fallbackError: Exception) {
                                    android.util.Log.e("AuthScreen", "Legacy Google sign-in fallback could not launch", fallbackError)
                                    errorMessage = "Google sign-in could not start. Please update Google Play services and try again."
                                    isGoogleLoading = false
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("AuthScreen", "Google sign-in failed", e)
                    errorMessage = "Google sign-in is temporarily unavailable. Please try again."
                } finally {
                    isGoogleLoading = false
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "auth_glow")
    val ambientGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_glow_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
            .drawBehind {
                // Top-center Pure White ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x33FFFFFF), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.15f),
                        radius = size.width * 0.75f
                    ),
                    alpha = ambientGlowAlpha
                )
                // Bottom Platinum halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x22E5E4E2), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.85f),
                        radius = size.width * 0.65f
                    ),
                    alpha = ambientGlowAlpha * 0.7f
                )
            }
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Hero Header Section
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Primary Brand Logo
                com.example.ui.components.CampusFlowPrimaryBrandLogo(
                    iconSize = 72.dp,
                    fontSize = 34.sp,
                    textColor = Color.White,
                    isVertical = true,
                    spacing = 12.dp
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Luxury segmented Tab Control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color(0xFF131318))
                    .border(1.dp, AppleBorderLight, RoundedCornerShape(50.dp))
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            if (activeTab == 0) Brush.horizontalGradient(
                                listOf(Color(0xFF282832), Color(0xFF1E1E26))
                            ) else Brush.linearGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        )
                        .then(
                            if (activeTab == 0) Modifier.border(
                                1.dp,
                                Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE5E5EA))),
                                RoundedCornerShape(50.dp)
                            ) else Modifier
                        )
                        .clickable {
                            com.example.ui.components.PremiumFeedback.triggerHaptic(context, 12)
                            activeTab = 0
                            errorMessage = ""
                            successMessage = ""
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Sign In",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeTab == 0) Color(0xFFFFFFFF) else AppleTextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            if (activeTab == 1) Brush.horizontalGradient(
                                listOf(Color(0xFF282832), Color(0xFF1E1E26))
                            ) else Brush.linearGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        )
                        .then(
                            if (activeTab == 1) Modifier.border(
                                1.dp,
                                Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE5E5EA))),
                                RoundedCornerShape(50.dp)
                            ) else Modifier
                        )
                        .clickable {
                            com.example.ui.components.PremiumFeedback.triggerHaptic(context, 12)
                            activeTab = 1
                            errorMessage = ""
                            successMessage = ""
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Create Account",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeTab == 1) Color(0xFFFFFFFF) else AppleTextSecondary
                    )
                }
            }

            // Luxury Obsidian Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF15151C)),
                shape = RoundedCornerShape(32.dp),
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x80FFFFFF),
                            Color(0x33E5E4E2),
                            Color(0x66D1D1D6)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 12.dp, shape = RoundedCornerShape(32.dp), spotColor = Color(0x33FFFFFF))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(26.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFFFFFFF), Color(0xFFD1D1D6))
                                    )
                                )
                        )
                        Text(
                            text = if (activeTab == 0) "Welcome Back" else "Register a New Account",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppleTextPrimary
                        )
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorMessage = ""; successMessage = "" },
                        label = { Text("Email address", color = AppleTextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = ApplePrimary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = Color(0xFF101014),
                            unfocusedContainerColor = Color(0xFF101014)
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .autofill(
                                autofillTypes = listOf(AutofillType.EmailAddress, AutofillType.Username),
                                onFill = { email = it }
                            )
                            .testTag("email_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMessage = ""; successMessage = "" },
                        label = { Text("Password", color = AppleTextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ApplePrimary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = Color(0xFF101014),
                            unfocusedContainerColor = Color(0xFF101014)
                        ),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = if (activeTab == 0) ImeAction.Done else ImeAction.Next
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .autofill(
                                autofillTypes = listOf(if (activeTab == 0) AutofillType.Password else AutofillType.NewPassword),
                                onFill = { password = it }
                            )
                            .testTag("password_input")
                    )

                    if (activeTab == 1) {
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it; errorMessage = ""; successMessage = "" },
                            label = { Text("Confirm Password", color = AppleTextSecondary) },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ApplePrimary) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight,
                                focusedTextColor = AppleTextPrimary,
                                unfocusedTextColor = AppleTextPrimary,
                                focusedContainerColor = Color(0xFF101014),
                                unfocusedContainerColor = Color(0xFF101014)
                            ),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .autofill(
                                    autofillTypes = listOf(AutofillType.NewPassword),
                                    onFill = { confirmPassword = it }
                                )
                        )

                    }

                    if (activeTab == 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.clickable { rememberMe = !rememberMe }
                            ) {
                                Checkbox(
                                    checked = rememberMe,
                                    onCheckedChange = { rememberMe = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = ApplePrimary,
                                        uncheckedColor = AppleTextTertiary,
                                        checkmarkColor = Color(0xFF0C0C0E)
                                    ),
                                    modifier = Modifier.testTag("remember_me_checkbox")
                                )
                                Text(
                                    text = "Remember Me",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AppleTextSecondary
                                )
                            }
                        }
                    }

                    if (rateLimitSeconds > 0) {
                        Surface(
                            color = ColorError.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(50.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ColorError.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Rate Limited",
                                    tint = ColorError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Rate Limit Active: Please wait ${rateLimitSeconds}s",
                                    color = ColorError,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = errorMessage.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = ColorError.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ColorError.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = ColorError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errorMessage,
                                    color = ColorError,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = successMessage.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = ColorSuccess.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ColorSuccess.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircleOutline,
                                    contentDescription = "Success",
                                    tint = ColorSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = successMessage,
                                    color = ColorSuccess,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                if (rateLimitSeconds > 0) Brush.horizontalGradient(
                                    listOf(Color(0xFF4A4A5A), Color(0xFF3A3A4A))
                                ) else Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFFFFFFFF),
                                        Color(0xFFF4F1EA),
                                        Color(0xFFE5E5EA)
                                    )
                                )
                            )
                            .clickable {
                                if (isLoading || isGoogleLoading) return@clickable
                                val (isLimited, remainingSec) = viewModel.checkAuthRateLimit()
                                if (isLimited || rateLimitSeconds > 0) {
                                    rateLimitSeconds = remainingSec.toInt().coerceAtLeast(rateLimitSeconds)
                                    errorMessage = "Rate limit active. Please wait $rateLimitSeconds seconds."
                                    return@clickable
                                }
                                if (email.isBlank() || password.isBlank()) {
                                    errorMessage = "Please fill in all fields."
                                    return@clickable
                                }
                                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
                                    errorMessage = "Please enter a valid email address."
                                    return@clickable
                                }

                                isLoading = true
                                errorMessage = ""
                                successMessage = ""

                                scope.launch {
                                    if (activeTab == 0) {
                                        // SIGN IN FLOW
                                        val result = viewModel.login(email, password)
                                        when (result) {
                                            is com.example.ui.viewmodel.AuthResult.Success -> {
                                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 35)
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                                    autofillManager?.commit()
                                                }
                                                if (rememberMe) {
                                                    prefs.edit().putBoolean("remember_me", true).putString("remembered_email", email.trim()).apply()
                                                } else {
                                                    prefs.edit().putBoolean("remember_me", false).remove("remembered_email").apply()
                                                }
                                                successMessage = "Signed in successfully!"
                                            }
                                            is com.example.ui.viewmodel.AuthResult.Error -> {
                                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 20)
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                                    autofillManager?.cancel()
                                                }
                                                errorMessage = result.message
                                                val (limitActive, remSec) = viewModel.checkAuthRateLimit()
                                                if (limitActive) {
                                                    rateLimitSeconds = remSec.toInt().coerceAtLeast(30)
                                                }
                                            }
                                        }
                                    } else {
                                        // CREATE ACCOUNT FLOW
                                        if (password.length < 6) {
                                            com.example.ui.components.PremiumFeedback.triggerHaptic(context, 20)
                                            errorMessage = "Password must be at least 6 characters."
                                            isLoading = false
                                            return@launch
                                        }
                                        if (password != confirmPassword) {
                                            com.example.ui.components.PremiumFeedback.triggerHaptic(context, 20)
                                            errorMessage = "Passwords do not match."
                                            isLoading = false
                                            return@launch
                                        }

                                        val result = viewModel.registerNewAccount(email, password)
                                        when (result) {
                                            is com.example.ui.viewmodel.AuthResult.Success -> {
                                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 35)
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                                    autofillManager?.commit()
                                                }
                                                successMessage = "Account created successfully! Logging you in..."
                                            }
                                            is com.example.ui.viewmodel.AuthResult.Error -> {
                                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 20)
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                                    autofillManager?.cancel()
                                                }
                                                errorMessage = result.message
                                                val (limitActive, remSec) = viewModel.checkAuthRateLimit()
                                                if (limitActive) {
                                                    rateLimitSeconds = remSec.toInt().coerceAtLeast(30)
                                                }
                                            }
                                        }
                                    }
                                    isLoading = false
                                }
                            }
                            .testTag("login_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color(0xFF09090C),
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = if (rateLimitSeconds > 0) "LOCKED (${rateLimitSeconds}s)" else if (activeTab == 0) "SIGN IN" else "CREATE ACCOUNT",
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                letterSpacing = 1.1.sp,
                                color = if (rateLimitSeconds > 0) Color(0xFFA0A0B0) else Color(0xFF09090C)
                            )
                        }
                    }
                }
            }

            // Elegant Gold & Platinum Divider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = AppleBorderLight)
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "◆",
                        fontSize = 8.sp,
                        color = ApplePrimary
                    )
                    Text(
                        text = "OR CONTINUE WITH",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleTextSecondary,
                        letterSpacing = 1.0.sp
                    )
                    Text(
                        text = "◆",
                        fontSize = 8.sp,
                        color = ApplePrimary
                    )
                }
                HorizontalDivider(modifier = Modifier.weight(1f), color = AppleBorderLight)
            }

            // Google Sign In (Launches Android Native Google Account Chooser)
            OutlinedButton(
                onClick = {
                    triggerGoogleSignInFlow()
                },
                shape = RoundedCornerShape(50.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF131318),
                    contentColor = AppleTextPrimary
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderGlass),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("google_login_button")
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            color = ApplePrimary,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        com.example.ui.components.GoogleLogoIcon(size = 22.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Continue with Google",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = AppleTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Meta-style "from EZflexz" branding footer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Text(
                    text = "from",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    color = AppleTextTertiary,
                    letterSpacing = 1.0.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "EZflexz",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppleTextPrimary,
                    letterSpacing = 1.6.sp
                )
            }
        }
    }

    if (showGoogleChooser) {
        var googleEmailInput by remember { mutableStateOf("") }
        var googlePasswordInput by remember { mutableStateOf("") }
        var googleConfirmPasswordInput by remember { mutableStateOf("") }
        var isPasswordVisible by remember { mutableStateOf(false) }
        var isConfirmPasswordVisible by remember { mutableStateOf(false) }
        var inputError by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showGoogleChooser = false },
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    com.example.ui.components.GoogleLogoIcon(size = 44.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Sign in with Google",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ApplePrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Enter your Google account and set a password for secure sign-in",
                        fontSize = 13.sp,
                        color = AppleSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OutlinedTextField(
                        value = googleEmailInput,
                        onValueChange = {
                            googleEmailInput = it
                            inputError = ""
                        },
                        label = { Text("Google Email address", color = AppleSecondary) },
                        placeholder = { Text("your.email@gmail.com", color = AppleTertiary) },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = ApplePrimary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = AppleSurface,
                            unfocusedContainerColor = AppleSurface
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().testTag("google_email_input")
                    )

                    OutlinedTextField(
                        value = googlePasswordInput,
                        onValueChange = {
                            googlePasswordInput = it
                            inputError = ""
                        },
                        label = { Text("Create Account Password", color = AppleSecondary) },
                        placeholder = { Text("At least 6 characters", color = AppleTertiary) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ApplePrimary) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility",
                                    tint = AppleSecondary
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = AppleSurface,
                            unfocusedContainerColor = AppleSurface
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().testTag("google_password_input")
                    )

                    OutlinedTextField(
                        value = googleConfirmPasswordInput,
                        onValueChange = {
                            googleConfirmPasswordInput = it
                            inputError = ""
                        },
                        label = { Text("Confirm Password", color = AppleSecondary) },
                        placeholder = { Text("Re-enter password", color = AppleTertiary) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ApplePrimary) },
                        trailingIcon = {
                            IconButton(onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible }) {
                                Icon(
                                    imageVector = if (isConfirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle confirm password visibility",
                                    tint = AppleSecondary
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = AppleSurface,
                            unfocusedContainerColor = AppleSurface
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().testTag("google_confirm_password_input")
                    )

                    Surface(
                        color = ApplePrimary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = ApplePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Creating a password allows signing into CampusFlow via Google or with Email & Password.",
                                fontSize = 11.sp,
                                color = AppleSecondary
                            )
                        }
                    }

                    if (inputError.isNotEmpty()) {
                        Text(
                            text = inputError,
                            color = ColorError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedEmail = googleEmailInput.trim()
                        val trimmedPass = googlePasswordInput.trim()
                        val trimmedConfirm = googleConfirmPasswordInput.trim()

                        if (trimmedEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                            inputError = "Please enter a valid Google email address."
                            return@Button
                        }
                        if (trimmedPass.length < 6) {
                            inputError = "Password must be at least 6 characters long."
                            return@Button
                        }
                        if (trimmedPass != trimmedConfirm) {
                            inputError = "Passwords do not match."
                            return@Button
                        }

                        showGoogleChooser = false
                        isGoogleLoading = true
                        scope.launch {
                            delay(600)
                            val res = viewModel.loginWithGoogle(trimmedEmail, trimmedPass)
                            if (res is com.example.ui.viewmodel.AuthResult.Success) {
                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                                com.example.ui.components.PremiumFeedback.triggerHaptic(context, 35)
                                successMessage = "Signed in with Google as $trimmedEmail!"
                            } else {
                                errorMessage = "Google Sign-In failed."
                            }
                            isGoogleLoading = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    shape = RoundedCornerShape(50.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("google_submit_button")
                ) {
                    Text("Continue with Google & Password", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, softWrap = true, textAlign = TextAlign.Center)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoogleChooser = false }) {
                    Text("Cancel", color = AppleSecondary)
                }
            },
            containerColor = AppleCardBg,
            shape = RoundedCornerShape(32.dp)
        )
    }

    if (showPasswordCreationModal && verifiedGoogleEmail != null) {
        val googleEmail = verifiedGoogleEmail!!
        var googlePasswordInput by remember { mutableStateOf("") }
        var googleConfirmPasswordInput by remember { mutableStateOf("") }
        var isPasswordVisible by remember { mutableStateOf(false) }
        var isConfirmPasswordVisible by remember { mutableStateOf(false) }
        var modalError by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPasswordCreationModal = false },
            title = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Verified Account",
                        tint = ApplePrimary,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Google Account Verified",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = ApplePrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = ApplePrimary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = googleEmail,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ApplePrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Create an app-specific password to finish setting up your CampusFlow account.",
                        fontSize = 12.sp,
                        color = AppleSecondary,
                        textAlign = TextAlign.Center
                    )

                    OutlinedTextField(
                        value = googlePasswordInput,
                        onValueChange = {
                            googlePasswordInput = it
                            modalError = ""
                        },
                        label = { Text("Create Password", color = AppleSecondary) },
                        placeholder = { Text("At least 6 characters", color = AppleTertiary) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ApplePrimary) },
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle password visibility",
                                    tint = AppleSecondary
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = AppleSurface,
                            unfocusedContainerColor = AppleSurface
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().testTag("verified_google_password_input")
                    )

                    OutlinedTextField(
                        value = googleConfirmPasswordInput,
                        onValueChange = {
                            googleConfirmPasswordInput = it
                            modalError = ""
                        },
                        label = { Text("Confirm Password", color = AppleSecondary) },
                        placeholder = { Text("Re-enter password", color = AppleTertiary) },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = ApplePrimary) },
                        trailingIcon = {
                            IconButton(onClick = { isConfirmPasswordVisible = !isConfirmPasswordVisible }) {
                                Icon(
                                    imageVector = if (isConfirmPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Toggle confirm password visibility",
                                    tint = AppleSecondary
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (isConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ApplePrimary,
                            unfocusedBorderColor = AppleBorderLight,
                            focusedTextColor = AppleTextPrimary,
                            unfocusedTextColor = AppleTextPrimary,
                            focusedContainerColor = AppleSurface,
                            unfocusedContainerColor = AppleSurface
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().testTag("verified_google_confirm_password_input")
                    )

                    if (modalError.isNotEmpty()) {
                        Text(
                            text = modalError,
                            color = ColorError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedPass = googlePasswordInput.trim()
                        val trimmedConfirm = googleConfirmPasswordInput.trim()

                        if (trimmedPass.length < 6) {
                            modalError = "Password must be at least 6 characters long."
                            return@Button
                        }
                        if (trimmedPass != trimmedConfirm) {
                            modalError = "Passwords do not match."
                            return@Button
                        }

                        showPasswordCreationModal = false
                        isGoogleLoading = true
                        scope.launch {
                            delay(300)
                            val res = viewModel.loginWithGoogle(googleEmail, trimmedPass)
                            if (res is com.example.ui.viewmodel.AuthResult.Success) {
                                com.example.ui.components.PremiumFeedback.playChime(context, com.example.ui.components.ChimeType.SUCCESS)
                                com.example.ui.components.AppleHapticFeedback.notification(context, com.example.ui.components.HapticNotification.SUCCESS)
                                successMessage = "Signed in with Google as $googleEmail!"
                            } else {
                                errorMessage = "Google Sign-In failed."
                            }
                            isGoogleLoading = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    shape = RoundedCornerShape(50.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("verified_google_submit_button")
                ) {
                    Text("Complete Google Sign-In", fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, softWrap = true, textAlign = TextAlign.Center)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordCreationModal = false }) {
                    Text("Cancel", color = AppleSecondary)
                }
            },
            containerColor = AppleCardBg,
            shape = RoundedCornerShape(32.dp)
        )
    }
}
