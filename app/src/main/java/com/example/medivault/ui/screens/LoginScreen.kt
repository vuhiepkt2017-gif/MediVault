package com.example.medivault.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.medivault.ui.viewmodel.HealthViewModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

@Composable
fun LoginScreen(
    viewModel: HealthViewModel,
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val isDark by viewModel.isDarkMode.collectAsState()
    val authState by viewModel.currentUser.collectAsState()

    LaunchedEffect(authState) {
        if (authState != null) {
            onLoginSuccess()
        }
    }

    // Google Sign-In Options (Request ID Token)
    val gso = remember {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(com.example.medivault.R.string.default_web_client_id))
            .requestEmail()
            .build()
    }
    
    // In Android Google Sign-In requires the client:
    val googleSignInClient = remember {
        GoogleSignIn.getClient(context, gso)
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken != null) {
                viewModel.signInWithGoogle(idToken)
            } else {
                android.widget.Toast.makeText(context, "Không lấy được ID Token từ Google.", android.widget.Toast.LENGTH_LONG).show()
            }
        } catch (e: ApiException) {
            e.printStackTrace()
            val errorDetail = when (e.statusCode) {
                10 -> "DEVELOPER_ERROR (Lỗi cấu hình SHA-1). Hãy đảm bảo bạn đã thêm SHA-1 của keystore debug (trên máy tính của bạn) vào cài đặt ứng dụng trên Firebase Console."
                7 -> "NETWORK_ERROR. Lỗi kết nối mạng, vui lòng kiểm tra lại Wifi/4G."
                12500 -> "SIGN_IN_FAILED. Đăng nhập thất bại. Vui lòng kiểm tra lại cấu hình Firebase."
                12501 -> "SIGN_IN_CANCELLED. Bạn đã hủy quá trình đăng nhập."
                else -> "Mã lỗi: ${e.statusCode} - ${e.localizedMessage}"
            }
            android.widget.Toast.makeText(
                context,
                "Lỗi đăng nhập Google: $errorDetail",
                android.widget.Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            e.printStackTrace()
            android.widget.Toast.makeText(context, "Lỗi: ${e.localizedMessage}", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val gradientColors = if (isDark) {
        listOf(Color(0xFF081C15), Color(0xFF1B4332), Color(0xFF081C15))
    } else {
        listOf(Color(0xFFE8F5E9), Color(0xFFE0F2F1), Color(0xFFE3F2FD))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(colors = gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // App Branding Icon
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(Color(0xFF00796B).copy(alpha = 0.15f), shape = RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.HealthAndSafety,
                    contentDescription = null,
                    tint = Color(0xFF00796B),
                    modifier = Modifier.size(56.dp)
                )
            }

            // App Title
            Text(
                text = "MediVault",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else Color(0xFF00695C)
            )

            // App Description
            Text(
                text = "Lưu trữ thông tin uống thuốc của gia đình bạn một cách an toàn và đồng bộ hóa đám mây thông minh.",
                fontSize = 16.sp,
                color = if (isDark) Color.Gray else Color(0xFF4A5568),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Google Sign In Button
            Button(
                onClick = {
                    val signInIntent = googleSignInClient.signInIntent
                    launcher.launch(signInIntent)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF00796B),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Medication,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Đăng nhập bằng Google",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
