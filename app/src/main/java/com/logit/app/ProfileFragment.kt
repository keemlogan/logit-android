package com.logit.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.logit.app.data.Repositories
import com.logit.app.data.sample.SampleFollows
import com.logit.app.data.sample.SampleLogs
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentProfileBinding
import com.logit.app.ui.explore.GridSpacingItemDecoration
import com.logit.app.ui.explore.LogDetailFragment
import com.logit.app.ui.explore.ProfileTileAdapter
import com.logit.app.util.showLoadErrorSnackbar
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val repository get() = Repositories.logs
    private lateinit var tileAdapter: ProfileTileAdapter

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
            binding.btnEditProfile.visibility = View.VISIBLE
            binding.btnShareProfile.visibility = View.VISIBLE
            binding.btnFollowPrimary.visibility = View.GONE
            binding.btnFollowOutlined.visibility = View.GONE
            binding.btnSignOut.visibility = View.VISIBLE
            binding.btnEditProfile.setOnClickListener {
                // No-op / Edit profile action
            }
            binding.btnShareProfile.setOnClickListener {
                // No-op / Share profile action
            }
            binding.btnSignOut.setOnClickListener {
                FirebaseAuth.getInstance().signOut()
                SampleUsers.resetMe()
                val intent = Intent(requireContext(), SignInActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                requireActivity().finish()
            }
        } else {
            binding.btnEditProfile.visibility = View.GONE
            binding.btnShareProfile.visibility = View.GONE
            binding.btnSignOut.visibility = View.GONE

            updateFollowButtonState(userId, profile.displayName)
        }

        // Profile Logs Grid
        binding.recyclerLogs.layoutManager = GridLayoutManager(requireContext(), 3)
        val gapPx = (2 * resources.displayMetrics.density).toInt()
        binding.recyclerLogs.addItemDecoration(GridSpacingItemDecoration(3, gapPx))

        tileAdapter = ProfileTileAdapter { log ->
            val fragment = LogDetailFragment.newInstance(log.id)
            (requireActivity() as? MainActivity)?.push(fragment)
        }
        binding.recyclerLogs.adapter = tileAdapter

        loadGrid()
    }

    private fun loadGrid() {
        _binding?.progressBar?.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val visibleLogs = repository.profileLogs(SampleUsers.ME.id, userId)
                _binding?.progressBar?.visibility = View.GONE
                tileAdapter.submitList(visibleLogs)
                val isEmpty = visibleLogs.isEmpty()
                binding.recyclerLogs.visibility = if (isEmpty) View.GONE else View.VISIBLE
                binding.tvEmpty.visibility = if (isEmpty) View.GONE else View.VISIBLE
            } catch (_: Exception) {
                _binding?.progressBar?.visibility = View.GONE
                tileAdapter.submitList(emptyList())
                binding.recyclerLogs.visibility = View.GONE
                binding.tvEmpty.visibility = View.VISIBLE
                _binding?.root?.let { view ->
                    showLoadErrorSnackbar(view) {
                        loadGrid()
                    }
                }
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
        binding.tvMutualNote.text = getString(R.string.mutual_note, firstName)
    }

    private fun updateFollowButtonState(targetUserId: String, displayName: String) {
        val iFollow = SampleFollows.doesFollow(SampleUsers.ME.id, targetUserId)
        val theyFollow = SampleFollows.doesFollow(targetUserId, SampleUsers.ME.id)
        val isMutual = iFollow && theyFollow

        val buttonText: String
        val usePrimary: Boolean

        when {
            isMutual -> {
                buttonText = getString(R.string.friends)
                usePrimary = false
            }
            iFollow -> {
                buttonText = getString(R.string.following_btn)
                usePrimary = false
            }
            theyFollow -> {
                buttonText = getString(R.string.follow_back)
                usePrimary = true
            }
            else -> {
                buttonText = getString(R.string.follow)
                usePrimary = true
            }
        }

        if (usePrimary) {
            binding.btnFollowPrimary.visibility = View.VISIBLE
            binding.btnFollowOutlined.visibility = View.GONE
            binding.btnFollowPrimary.text = buttonText
            binding.btnFollowPrimary.setOnClickListener {
                SampleFollows.toggleFollow(targetUserId)
                updateStats(targetUserId)
                updateProfileMeta(targetUserId, displayName)
                updateFollowButtonState(targetUserId, displayName)
                loadGrid()
            }
        } else {
            binding.btnFollowPrimary.visibility = View.GONE
            binding.btnFollowOutlined.visibility = View.VISIBLE
            binding.btnFollowOutlined.text = buttonText
            binding.btnFollowOutlined.setOnClickListener {
                SampleFollows.toggleFollow(targetUserId)
                updateStats(targetUserId)
                updateProfileMeta(targetUserId, displayName)
                updateFollowButtonState(targetUserId, displayName)
                loadGrid()
            }
        }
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
