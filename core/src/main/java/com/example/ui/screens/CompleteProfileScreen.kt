package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DoshaType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.theme.SuccessJade

@Composable
fun CompleteProfileScreen(
    profile: UserProfile,
    role: UserRole,
    isBusy: Boolean,
    title: String = "Complete Customer Details",
    subtitle: String = "All fields below are required for order delivery, invoices, and tracking updates.",
    serverError: String? = null,
    onSubmit: (
        firstName: String,
        lastName: String,
        phone: String,
        address: String,
        city: String,
        state: String,
        country: String,
        pincode: String,
        dosha: DoshaType,
        role: UserRole
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var firstName by remember(profile.userId) { mutableStateOf(profile.firstName) }
    var lastName by remember(profile.userId) { mutableStateOf(profile.lastName) }
    var phone by remember(profile.userId) { mutableStateOf(profile.phone) }
    var address by remember(profile.userId) { mutableStateOf(profile.address) }
    var city by remember(profile.userId) { mutableStateOf(profile.city) }
    var stateName by remember(profile.userId) { mutableStateOf(profile.state) }
    var country by remember(profile.userId) { mutableStateOf(profile.country.ifBlank { "India" }) }
    var pincode by remember(profile.userId) { mutableStateOf(profile.pincode) }
    var dosha by remember(profile.userId) { mutableStateOf(DoshaType.fromKey(profile.doshaProfile)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = "Verified email",
                        tint = SuccessJade,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Verified Email",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = profile.email.ifBlank { "Google Verified Account" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it; errorMessage = null },
                            label = { Text("First Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("signup_first_name_input")
                        )
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it; errorMessage = null },
                            label = { Text("Last Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("signup_last_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; errorMessage = null },
                        label = { Text("Mobile Number *") },
                        placeholder = { Text("e.g. +91 9876543210") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_phone_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it; errorMessage = null },
                        label = { Text("Street Address *") },
                        placeholder = { Text("House/Flat No., Street, Landmark") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("signup_address_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it; errorMessage = null },
                            label = { Text("City *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("signup_city_input")
                        )
                        OutlinedTextField(
                            value = pincode,
                            onValueChange = { pincode = it; errorMessage = null },
                            label = { Text("Pincode *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("signup_pincode_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = stateName,
                            onValueChange = { stateName = it; errorMessage = null },
                            label = { Text("State *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("signup_state_input")
                        )
                        OutlinedTextField(
                            value = country,
                            onValueChange = { country = it; errorMessage = null },
                            label = { Text("Country *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("signup_country_input")
                        )
                    }

                    Text("Prakriti / Dosha Profile (Optional)", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DoshaType.entries) { d ->
                            FilterChip(
                                selected = dosha == d,
                                onClick = { dosha = d },
                                label = { Text(d.label) }
                            )
                        }
                    }

                    val visibleError = errorMessage ?: serverError
                    if (!visibleError.isNullOrBlank()) {
                        Text(
                            text = visibleError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = {
                            val phoneDigits = phone.filter { it.isDigit() }
                            errorMessage = when {
                                firstName.trim().isEmpty() -> "First name is required."
                                lastName.trim().isEmpty() -> "Last name is required."
                                phoneDigits.length !in 10..15 -> "Enter a valid mobile number (10–15 digits)."
                                address.trim().length < 5 -> "Enter your full street address (min 5 characters)."
                                city.trim().isEmpty() -> "City is required."
                                stateName.trim().isEmpty() -> "State is required."
                                country.trim().isEmpty() -> "Country is required."
                                pincode.trim().length !in 4..12 -> "Enter a valid pincode / postal code."
                                else -> null
                            }
                            if (errorMessage == null) {
                                onSubmit(
                                    firstName, lastName, phone, address, city,
                                    stateName, country, pincode, dosha, role
                                )
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("complete_signup_button")
                    ) {
                        Text(if (isBusy) "Saving Details..." else "Save & Continue")
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("complete_signup_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use a different account")
                }
            }
        }
    }
}
