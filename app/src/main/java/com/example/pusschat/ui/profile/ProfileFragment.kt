package com.example.pusschat.ui.profile

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.bumptech.glide.Glide
import com.example.pusschat.LoginActivity
import com.example.pusschat.databinding.FragmentProfileBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class ProfileFragment : Fragment() {
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private val getContent = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { uploadProfilePicture(it) }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadUserProfile()
        setupButtons()
    }

    private fun loadUserProfile() {
        val currentUser = auth.currentUser ?: return
        binding.emailInput.setText(currentUser.email)
        binding.nameInput.setText(currentUser.displayName)

        // Load profile picture
        currentUser.photoUrl?.let { photoUrl ->
            Glide.with(this)
                .load(photoUrl)
                .circleCrop()
                .into(binding.profileImage)
        }

        // Load additional user data from Firestore
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val userDoc = db.collection("users")
                    .document(currentUser.uid)
                    .get()
                    .await()

                val name = userDoc.getString("name")
                val photoUrl = userDoc.getString("photoUrl")
                
                withContext(Dispatchers.Main) {
                    if (!name.isNullOrEmpty()) {
                        binding.nameInput.setText(name)
                    }
                    if (!photoUrl.isNullOrEmpty()) {
                        Glide.with(this@ProfileFragment)
                            .load(photoUrl)
                            .circleCrop()
                            .into(binding.profileImage)
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to load profile: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun setupButtons() {
        binding.profileImage.setOnClickListener {
            getContent.launch("image/*")
        }

        binding.saveButton.setOnClickListener {
            saveProfileChanges()
        }

        binding.signOutButton.setOnClickListener {
            signOut()
        }
    }

    private fun uploadProfilePicture(uri: Uri) {
        val currentUser = auth.currentUser ?: return
        val storageRef = storage.reference.child("profile_pictures/${currentUser.uid}")

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Upload image
                val uploadTask = storageRef.putFile(uri).await()
                val downloadUrl = storageRef.downloadUrl.await().toString()

                // Update Firestore
                db.collection("users")
                    .document(currentUser.uid)
                    .update("photoUrl", downloadUrl)
                    .await()

                // Update Firebase Auth profile
                val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                    .setPhotoUri(Uri.parse(downloadUrl))
                    .build()
                currentUser.updateProfile(profileUpdates).await()

                withContext(Dispatchers.Main) {
                    Glide.with(this@ProfileFragment)
                        .load(downloadUrl)
                        .circleCrop()
                        .into(binding.profileImage)
                    Toast.makeText(context, "Profile picture updated", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Failed to upload picture: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun saveProfileChanges() {
        val currentUser = auth.currentUser ?: return
        val newName = binding.nameInput.text?.toString()?.trim()

        if (!newName.isNullOrEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // Update Firestore
                    db.collection("users")
                        .document(currentUser.uid)
                        .update("name", newName)
                        .await()

                    // Update Firebase Auth profile
                    val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setDisplayName(newName)
                        .build()
                    currentUser.updateProfile(profileUpdates).await()

                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Profile updated successfully", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Failed to update profile: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun signOut() {
        auth.signOut()
        val intent = Intent(context, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
} 