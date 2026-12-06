package com.logit.app

import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.logit.app.auth.signOutAndClear
import com.logit.app.data.Repositories
import com.logit.app.data.firestore.FirestoreFollows
import com.logit.app.data.firestore.FirestoreUsers
import com.logit.app.data.model.UserProfile
import com.logit.app.data.sample.SampleFollows
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentProfileBinding
import com.logit.app.ui.explore.GridSpacingItemDecoration
import com.logit.app.ui.explore.LogDetailFragment
import com.logit.app.ui.explore.ProfileTileAdapter
import com.logit.app.util.showLoadErrorSnackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import androidx.lifecycle.lifecycleScope

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private var snackbar: Snackbar? = null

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
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id
        val isOwnProfile = userId == currentUserId

        // Header
        binding.tvUsername.text = getString(R.string.profile_username_format, profile.username)
        if (isOwnProfile) {
            binding.btnBack.visibility = View.GONE
            binding.btnEditProfile.visibility = View.VISIBLE
            binding.btnShareProfile.visibility = View.VISIBLE
            binding.btnFollowPrimary.visibility = View.GONE
            binding.btnFollowOutlined.visibility = View.GONE
            binding.btnSignOut.visibility = View.VISIBLE
            binding.btnEditProfile.setOnClickListener {
                showEditBioDialog(SampleUsers.ME)
            }
            binding.btnShareProfile.setOnClickListener {
                val me = SampleUsers.ME
                val text = getString(R.string.profile_share_text, me.username)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, text)
                    type = "text/plain"
                }
                val chooserIntent = Intent.createChooser(sendIntent, getString(R.string.share_profile))
                requireContext().startActivity(chooserIntent)
            }
            binding.btnSignOut.setOnClickListener {
                showSignOutDialog()
            }
            // Avatar
            val initials = profile.displayName.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()
            binding.avatar.text = initials

            // Bio
            binding.tvDisplayName.text = profile.displayName
            binding.tvBio.text = profile.bio
            binding.tvBio.visibility = if (profile.bio.isEmpty()) View.GONE else View.VISIBLE
        } else {
            binding.btnBack.visibility = View.VISIBLE
            binding.btnBack.setOnClickListener {
                requireActivity().supportFragmentManager.popBackStack()
            }
            binding.tvUsername.text = ""
            binding.tvDisplayName.text = ""
            binding.tvBio.text = ""
            binding.tvBio.visibility = View.GONE
            binding.avatar.text = ""
            binding.btnEditProfile.visibility = View.GONE
            binding.btnShareProfile.visibility = View.GONE
            binding.btnFollowPrimary.visibility = View.GONE
            binding.btnFollowOutlined.visibility = View.GONE
            binding.btnSignOut.visibility = View.GONE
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

        loadProfileData()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            snackbar?.dismiss()
            snackbar = null
        } else {
            loadProfileData()
        }
    }

    internal fun loadProfileData() {
        snackbar?.dismiss()
        snackbar = null
        _binding?.progressBar?.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id
                val isSignedIn = FirebaseAuth.getInstance().currentUser != null
                val isOwnProfile = userId == currentUserId
                val profile = if (isOwnProfile) {
                    try {
                        FirestoreUsers.get(userId) ?: SampleUsers.ME
                    } catch (_: Exception) {
                        SampleUsers.ME
                    }
                } else {
                    var fetched: UserProfile? = null
                    try {
                        fetched = withTimeoutOrNull(5_000) { FirestoreUsers.get(userId) }
                    } catch (_: Exception) {}

                    fetched ?: throw IllegalStateException("Profile not cached")
                }

                if (_binding == null) return@launch

                // Header
                binding.tvUsername.text = getString(R.string.profile_username_format, profile.username)
                val initials = profile.displayName.split(" ")
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .take(2)
                    .joinToString("")
                    .uppercase()
                binding.avatar.text = initials
                binding.tvDisplayName.text = profile.displayName
                binding.tvBio.text = profile.bio
                binding.tvBio.visibility = if (profile.bio.isEmpty()) View.GONE else View.VISIBLE

                val followersCount: Int
                val followingCount: Int
                val doesFollowMe: Boolean
                val isMutual: Boolean
                val iFollow: Boolean

                if (isSignedIn) {
                    followersCount = FirestoreFollows.followerCount(userId)
                    followingCount = FirestoreFollows.followingCount(userId)
                    doesFollowMe = FirestoreFollows.doesFollow(userId, currentUserId)
                    isMutual = FirestoreFollows.isMutual(currentUserId, userId)
                    iFollow = FirestoreFollows.doesFollow(currentUserId, userId)
                } else {
                    followersCount = SampleFollows.followerCount(userId)
                    followingCount = SampleFollows.followingCount(userId)
                    doesFollowMe = SampleFollows.doesFollow(userId, SampleUsers.ME.id)
                    isMutual = SampleFollows.isMutual(SampleUsers.ME.id, userId)
                    iFollow = SampleFollows.doesFollow(SampleUsers.ME.id, userId)
                }

                if (_binding == null) return@launch

                // Grid logs
                val visibleLogs = repository.profileLogs(currentUserId, userId)

                if (_binding == null) return@launch

                // Stats
                val logsCount = visibleLogs.size
                binding.tvLogsValue.text = getString(R.string.stat_count_format, logsCount)
                binding.tvFollowersValue.text = getString(R.string.stat_count_format, followersCount)
                binding.tvFollowingValue.text = getString(R.string.stat_count_format, followingCount)

                binding.layoutFollowers.setOnClickListener {
                    showFollowsListDialog(isFollowers = true)
                }
                binding.layoutFollowing.setOnClickListener {
                    showFollowsListDialog(isFollowers = false)
                }

                // Meta
                val firstName = profile.displayName.split(" ").firstOrNull() ?: profile.displayName
                binding.tvFollowsYouTag.visibility = if (!isOwnProfile && doesFollowMe) View.VISIBLE else View.GONE
                binding.tvMutualNote.visibility = if (!isOwnProfile && isMutual) View.VISIBLE else View.GONE
                binding.tvMutualNote.text = getString(R.string.mutual_note, firstName)

                // Buttons
                if (isOwnProfile) {
                    binding.btnEditProfile.visibility = View.VISIBLE
                    binding.btnShareProfile.visibility = View.VISIBLE
                    binding.btnFollowPrimary.visibility = View.GONE
                    binding.btnFollowOutlined.visibility = View.GONE
                    binding.btnSignOut.visibility = View.VISIBLE
                    binding.btnEditProfile.setOnClickListener {
                        showEditBioDialog(profile)
                    }
                    binding.btnShareProfile.setOnClickListener {
                        val text = getString(R.string.profile_share_text, profile.username)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, text)
                            type = "text/plain"
                        }
                        val chooserIntent = Intent.createChooser(sendIntent, getString(R.string.share_profile))
                        requireContext().startActivity(chooserIntent)
                    }
                    binding.btnSignOut.setOnClickListener {
                        showSignOutDialog()
                    }
                } else {
                    binding.btnEditProfile.visibility = View.GONE
                    binding.btnShareProfile.visibility = View.GONE
                    binding.btnSignOut.visibility = View.GONE

                    val theyFollow = doesFollowMe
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

                    val clickListener = View.OnClickListener {
                        val executeToggle = {
                            viewLifecycleOwner.lifecycleScope.launch {
                                try {
                                    binding.btnFollowPrimary.isEnabled = false
                                    binding.btnFollowOutlined.isEnabled = false
                                    var timedOut = false
                                    if (isSignedIn) {
                                        if (iFollow) {
                                            val success = FirestoreFollows.unfollow(currentUserId, userId)
                                            if (!success) timedOut = true
                                        } else {
                                            val success = FirestoreFollows.follow(currentUserId, userId)
                                            if (!success) timedOut = true
                                        }
                                    } else {
                                        SampleFollows.toggleFollow(userId)
                                    }
                                    if (_binding == null) return@launch
                                    loadProfileData()
                                    if (timedOut) {
                                        val anchor = activity?.findViewById<View>(R.id.bottomNav)
                                        Snackbar.make(binding.root, getString(R.string.profile_saved_offline), Snackbar.LENGTH_LONG)
                                            .setAnchorView(anchor)
                                            .show()
                                    }
                                } catch (e: Exception) {
                                    if (e is CancellationException) throw e
                                } finally {
                                    _binding?.btnFollowPrimary?.isEnabled = true
                                    _binding?.btnFollowOutlined?.isEnabled = true
                                }
                            }
                        }

                        if (iFollow) {
                            MaterialAlertDialogBuilder(requireContext())
                                .setMessage(getString(R.string.profile_dialog_unfollow_title, profile.username))
                                .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                                    dialog.dismiss()
                                }
                                .setPositiveButton(getString(R.string.profile_unfollow)) { dialog, _ ->
                                    dialog.dismiss()
                                    executeToggle()
                                }
                                .show()
                        } else {
                            executeToggle()
                        }
                    }

                    if (usePrimary) {
                        binding.btnFollowPrimary.visibility = View.VISIBLE
                        binding.btnFollowOutlined.visibility = View.GONE
                        binding.btnFollowPrimary.text = buttonText
                        binding.btnFollowPrimary.setOnClickListener(clickListener)
                    } else {
                        binding.btnFollowPrimary.visibility = View.GONE
                        binding.btnFollowOutlined.visibility = View.VISIBLE
                        binding.btnFollowOutlined.text = buttonText
                        binding.btnFollowOutlined.setOnClickListener(clickListener)
                    }
                }

                // Grid logs
                _binding?.progressBar?.visibility = View.GONE
                tileAdapter.submitList(visibleLogs)
                val isEmpty = visibleLogs.isEmpty()
                binding.recyclerLogs.visibility = if (isEmpty) View.GONE else View.VISIBLE
                binding.tvEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE

            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _binding?.progressBar?.visibility = View.GONE
                tileAdapter.submitList(emptyList())
                _binding?.recyclerLogs?.visibility = View.GONE
                _binding?.tvEmpty?.text = getString(R.string.profile_empty_load_failed)
                _binding?.tvEmpty?.visibility = View.VISIBLE
                if (!isHidden) {
                    _binding?.root?.let { view ->
                        val anchor = activity?.findViewById<View>(R.id.bottomNav)
                        snackbar = showLoadErrorSnackbar(
                            view = view,
                            message = getString(R.string.profile_error_load_failed),
                            anchorView = anchor
                        ) {
                            loadProfileData()
                        }
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        snackbar?.dismiss()
        snackbar = null
        _binding = null
    }

    private fun showSignOutDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(getString(R.string.profile_dialog_sign_out_message))
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                dialog.dismiss()
            }
            .setPositiveButton(R.string.sign_out) { dialog, _ ->
                dialog.dismiss()
                signOutAndClear(requireContext())
                val intent = Intent(requireContext(), SignInActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                requireActivity().finish()
            }
            .show()
    }

    private fun showEditBioDialog(profile: UserProfile) {
        val context = requireContext()
        val textInputLayout = com.google.android.material.textfield.TextInputLayout(context).apply {
            hint = getString(R.string.profile_edit_bio_hint)
            isCounterEnabled = true
            counterMaxLength = 150
        }
        val currentBio = _binding?.tvBio?.text?.toString() ?: profile.bio
        val editText = EditText(context).apply {
            setText(currentBio)
            filters = arrayOf(InputFilter.LengthFilter(150))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
            setSelection(text.length)
        }
        textInputLayout.addView(editText)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(context).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(textInputLayout, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(getString(R.string.profile_edit_bio_title))
            .setView(container)
            .setNegativeButton(android.R.string.cancel) { dialog, _ ->
                dialog.dismiss()
            }
            .setPositiveButton(R.string.save) { dialog, _ ->
                val newBio = editText.text.toString().trim()
                dialog.dismiss()
                val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: userId
                val isSignedIn = FirebaseAuth.getInstance().currentUser != null
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        var timedOut = false
                        if (isSignedIn) {
                            try {
                                val res = withTimeoutOrNull(10_000) {
                                    FirebaseFirestore.getInstance().collection("users").document(currentUserId)
                                        .update("bio", newBio).await()
                                    true
                                }
                                if (res == null) {
                                    timedOut = true
                                }
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                val currentProfile = withTimeoutOrNull(5_000) {
                                    FirestoreUsers.get(currentUserId)
                                }
                                if (currentProfile != null) {
                                    val res = withTimeoutOrNull(10_000) {
                                        FirebaseFirestore.getInstance().collection("users").document(currentUserId)
                                            .update("bio", newBio).await()
                                        true
                                    }
                                    if (res == null) timedOut = true
                                } else {
                                    val res = withTimeoutOrNull(10_000) {
                                        FirestoreUsers.save(profile.copy(bio = newBio))
                                        true
                                    }
                                    if (res == null) timedOut = true
                                }
                            }
                        }
                        if (userId == SampleUsers.ME.id || currentUserId == SampleUsers.ME.id) {
                            SampleUsers.ME = SampleUsers.ME.copy(bio = newBio)
                        }
                        if (_binding == null) return@launch
                        binding.tvBio.text = newBio
                        binding.tvBio.visibility = if (newBio.isEmpty()) View.GONE else View.VISIBLE
                        if (timedOut) {
                            val anchor = activity?.findViewById<View>(R.id.bottomNav)
                            Snackbar.make(binding.root, getString(R.string.profile_saved_offline), Snackbar.LENGTH_LONG)
                                .setAnchorView(anchor)
                                .show()
                        }
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        if (_binding != null) {
                            showLoadErrorSnackbar(binding.root, getString(R.string.profile_error_save_bio_failed)) {
                                showEditBioDialog(profile)
                            }
                        }
                    }
                }
            }
            .show()
    }

    private fun showFollowsListDialog(isFollowers: Boolean) {
        val titleRes = if (isFollowers) R.string.follow_list_followers_title else R.string.follow_list_following_title
        val isSignedIn = FirebaseAuth.getInstance().currentUser != null

        viewLifecycleOwner.lifecycleScope.launch {
            val users = try {
                if (isSignedIn) {
                    val ids = if (isFollowers) FirestoreFollows.followerIds(userId) else FirestoreFollows.followingIds(userId)
                    ids.mapNotNull { id ->
                        try {
                            withTimeoutOrNull(5_000) { FirestoreUsers.get(id) }
                        } catch (_: Exception) {
                            null
                        }
                    }
                } else {
                    val ids = if (isFollowers) SampleFollows.followerIds(userId) else SampleFollows.followingIds(userId)
                    ids.mapNotNull { id -> SampleUsers.get(id) }
                }
            } catch (_: Exception) {
                emptyList()
            }

            if (_binding == null) return@launch

            val builder = MaterialAlertDialogBuilder(requireContext())
                .setTitle(titleRes)

            if (users.isEmpty()) {
                builder.setMessage(getString(R.string.follow_list_empty))
                    .setPositiveButton(android.R.string.ok, null)
            } else {
                val items = users.map { "${it.displayName} (@${it.username})" }.toTypedArray()
                builder.setItems(items) { dialog, which ->
                    dialog.dismiss()
                    val targetUser = users[which]
                    (requireActivity() as? MainActivity)?.push(newInstance(targetUser.id))
                }
            }
            builder.show()
        }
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
