package com.logit.app

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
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
        binding = ActivitySignInBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
    }

    private fun setupUI() {
        updateModeUI()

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
            }
            if (password.isEmpty()) {
                binding.passwordTextInputLayout.error = "Password is required"
                hasError = true
            }
            if (hasError) return@setOnClickListener

            binding.btnSubmit.isEnabled = false

            val auth = FirebaseAuth.getInstance()
            if (isSignUpMode) {
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this) { task ->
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
                            binding.btnSubmit.isEnabled = true
                            val errorMsg = task.exception?.localizedMessage ?: "Sign up failed"
                            binding.emailTextInputLayout.error = errorMsg
                        }
                    }
            } else {
                auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this) { task ->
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
                            binding.btnSubmit.isEnabled = true
                            val errorMsg = task.exception?.localizedMessage ?: "Sign in failed"
                            binding.emailTextInputLayout.error = errorMsg
                        }
                    }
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
}
