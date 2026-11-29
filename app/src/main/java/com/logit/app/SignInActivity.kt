package com.logit.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.logit.app.databinding.ActivitySignInBinding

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
