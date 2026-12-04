package com.logit.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.logit.app.data.firestore.FirestoreUsers
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.ActivitySignInBinding
import kotlinx.coroutines.launch

class SignInActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySignInBinding
    private var isSignUpMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isSignUpMode = savedInstanceState?.getBoolean(KEY_IS_SIGN_UP_MODE, false) ?: false
        binding = ActivitySignInBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_IS_SIGN_UP_MODE, isSignUpMode)
    }

    private fun setupUI() {
        updateModeUI()

        binding.emailInput.doAfterTextChanged {
            binding.emailTextInputLayout.error = null
        }
        binding.passwordInput.doAfterTextChanged {
            binding.passwordTextInputLayout.error = null
        }

        binding.btnToggleMode.setOnClickListener {
            isSignUpMode = !isSignUpMode
            binding.emailTextInputLayout.error = null
            binding.passwordTextInputLayout.error = null
            updateModeUI()
        }

        binding.btnSubmit.setOnClickListener {
            val email = binding.emailInput.text?.toString()?.trim().orEmpty()
            val password = binding.passwordInput.text?.toString()?.trim().orEmpty()

            binding.emailTextInputLayout.error = null
            binding.passwordTextInputLayout.error = null

            var hasError = false
            if (email.isEmpty()) {
                binding.emailTextInputLayout.error = "Email is required"
                hasError = true
            } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.emailTextInputLayout.error = "Enter a valid email."
                hasError = true
            }
            if (password.isEmpty()) {
                binding.passwordTextInputLayout.error = "Password is required"
                hasError = true
            }
            if (hasError) return@setOnClickListener

            binding.btnSubmit.isEnabled = false

            val auth = FirebaseAuth.getInstance()
            val handleComplete = { task: com.google.android.gms.tasks.Task<*> ->
                binding.btnSubmit.isEnabled = true
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    if (user != null) {
                        SampleUsers.updateMe(user.uid, user.email)
                        lifecycleScope.launch {
                            try {
                                val existing = FirestoreUsers.get(user.uid)
                                if (existing == null) {
                                    FirestoreUsers.save(SampleUsers.ME)
                                } else {
                                    SampleUsers.ME = SampleUsers.ME.copy(bio = existing.bio)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                } else {
                    val exception = task.exception
                    val errorMsg = when (exception) {
                        is com.google.firebase.auth.FirebaseAuthWeakPasswordException -> "Password must be at least 6 characters."
                        is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException -> {
                            if (isSignUpMode) "Enter a valid email." else "Wrong email or password."
                        }
                        is com.google.firebase.auth.FirebaseAuthUserCollisionException -> "That email is already used."
                        is com.google.firebase.FirebaseNetworkException -> "Check your connection."
                        else -> {
                            val msg = exception?.localizedMessage?.lowercase() ?: ""
                            when {
                                msg.contains("network") || msg.contains("connect") || msg.contains("internet") -> "Check your connection."
                                msg.contains("already in use") || msg.contains("collision") -> "That email is already used."
                                msg.contains("password") && (msg.contains("weak") || msg.contains("short") || msg.contains("6")) -> "Password must be at least 6 characters."
                                msg.contains("email") || msg.contains("invalid") || msg.contains("bad") -> "Enter a valid email."
                                else -> "Wrong email or password."
                            }
                        }
                    }
                    if (errorMsg == "Password must be at least 6 characters.") {
                        binding.passwordTextInputLayout.error = errorMsg
                    } else {
                        binding.emailTextInputLayout.error = errorMsg
                    }
                }
            }

            if (isSignUpMode) {
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, handleComplete)
            } else {
                auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, handleComplete)
            }
        }
    }

    private fun updateModeUI() {
        if (isSignUpMode) {
            binding.btnSubmit.text = getString(R.string.create_account_action)
            binding.btnToggleMode.text = getString(R.string.have_account)
        } else {
            binding.btnSubmit.text = getString(R.string.sign_in)
            binding.btnToggleMode.text = getString(R.string.create_account)
        }
    }

    companion object {
        private const val KEY_IS_SIGN_UP_MODE = "is_sign_up_mode"
    }
}
