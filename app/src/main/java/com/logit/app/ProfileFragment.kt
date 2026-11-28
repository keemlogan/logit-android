package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.logit.app.data.sample.SampleFollows
import com.logit.app.data.sample.SampleLogs
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentProfileBinding

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val userId: String by lazy {
        arguments?.getString(ARG_USER_ID) ?: SampleUsers.ME.id
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val profile = SampleUsers.get(userId)
        val isOwnProfile = userId == SampleUsers.ME.id

        // Header
        binding.tvUsername.text = "@${profile.username}"
        if (isOwnProfile) {
            binding.btnBack.visibility = View.GONE
        } else {
            binding.btnBack.visibility = View.VISIBLE
            binding.btnBack.setOnClickListener {
                requireActivity().supportFragmentManager.popBackStack()
            }
        }

        // Avatar
        val initials = profile.displayName.split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
        binding.avatar.text = initials

        // Stats
        updateStats(userId)

        // Bio
        binding.tvDisplayName.text = profile.displayName
        binding.tvBio.text = profile.bio
        binding.tvBio.visibility = if (profile.bio.isEmpty()) View.GONE else View.VISIBLE

        // Follows you tag & Mutual note
        updateProfileMeta(userId, profile.displayName)

        // Buttons
        if (isOwnProfile) {
            binding.btnFirst.visibility = View.VISIBLE
            binding.btnSecond.visibility = View.VISIBLE
            binding.btnFirst.text = getString(R.string.edit_profile)
            binding.btnSecond.text = getString(R.string.share_profile)
            applyOutlinedButtonStyle(binding.btnFirst)
            applyOutlinedButtonStyle(binding.btnSecond)
            binding.btnFirst.setOnClickListener {
                // No-op / Edit profile action
            }
            binding.btnSecond.setOnClickListener {
                // No-op / Share profile action
            }
        } else {
            binding.btnFirst.visibility = View.VISIBLE
            binding.btnSecond.visibility = View.GONE

            updateFollowButtonState(userId)

            binding.btnFirst.setOnClickListener {
                SampleFollows.toggleFollow(userId)
                updateStats(userId)
                updateProfileMeta(userId, profile.displayName)
                updateFollowButtonState(userId)
            }
        }
    }

    private fun updateStats(targetUserId: String) {
        val logsCount = SampleLogs.all.count { it.authorId == targetUserId }
        val followersCount = SampleFollows.followerCount(targetUserId)
        val followingCount = SampleFollows.followingCount(targetUserId)

        binding.tvLogsValue.text = logsCount.toString()
        binding.tvFollowersValue.text = followersCount.toString()
        binding.tvFollowingValue.text = followingCount.toString()
    }

    private fun updateProfileMeta(targetUserId: String, displayName: String) {
        val doesFollowMe = SampleFollows.doesFollow(targetUserId, SampleUsers.ME.id)
        val isMutual = SampleFollows.isMutual(SampleUsers.ME.id, targetUserId)
        val firstName = displayName.split(" ").firstOrNull() ?: displayName

        binding.tvFollowsYouTag.visibility = if (targetUserId != SampleUsers.ME.id && doesFollowMe) View.VISIBLE else View.GONE
        binding.tvMutualNote.visibility = if (targetUserId != SampleUsers.ME.id && isMutual) View.VISIBLE else View.GONE
        binding.tvMutualNote.text = "You follow each other, so you also see $firstName's Friends-only logs."
    }

    private fun updateFollowButtonState(targetUserId: String) {
        val iFollow = SampleFollows.doesFollow(SampleUsers.ME.id, targetUserId)
        val theyFollow = SampleFollows.doesFollow(targetUserId, SampleUsers.ME.id)
        val isMutual = iFollow && theyFollow

        val buttonText: String
        val isPrimary: Boolean

        when {
            isMutual -> {
                buttonText = getString(R.string.friends)
                isPrimary = false
            }
            iFollow -> {
                buttonText = getString(R.string.following_btn)
                isPrimary = false
            }
            theyFollow -> {
                buttonText = getString(R.string.follow_back)
                isPrimary = true
            }
            else -> {
                buttonText = getString(R.string.follow)
                isPrimary = true
            }
        }

        binding.btnFirst.text = buttonText
        if (isPrimary) {
            applyPrimaryButtonStyle(binding.btnFirst)
        } else {
            applyOutlinedButtonStyle(binding.btnFirst)
        }
    }

    private fun applyPrimaryButtonStyle(button: com.google.android.material.button.MaterialButton) {
        button.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), R.color.navy))
        button.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
        button.strokeWidth = 0
    }

    private fun applyOutlinedButtonStyle(button: com.google.android.material.button.MaterialButton) {
        button.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), R.color.white))
        button.setTextColor(ContextCompat.getColor(requireContext(), R.color.navy))
        button.strokeWidth = (1 * resources.displayMetrics.density).toInt()
        button.setStrokeColorResource(R.color.line)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_USER_ID = "user_id"

        fun newInstance(userId: String): ProfileFragment {
            return ProfileFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_USER_ID, userId)
                }
            }
        }
    }
}
