package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
        val logsCount = SampleLogs.all.count { it.authorId == userId }
        val followersCount = SampleFollows.followerCount(userId)
        val followingCount = SampleFollows.followingCount(userId)

        binding.tvLogsValue.text = logsCount.toString()
        binding.tvFollowersValue.text = followersCount.toString()
        binding.tvFollowingValue.text = followingCount.toString()

        // Bio
        binding.tvDisplayName.text = profile.displayName
        binding.tvBio.text = profile.bio
        binding.tvBio.visibility = if (profile.bio.isEmpty()) View.GONE else View.VISIBLE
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
