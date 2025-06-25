package com.example.communicationbook

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityTeacherPostInputBinding
import com.example.communicationbook.databinding.ItemPostContentImageBinding
import com.example.communicationbook.databinding.ItemPostContentTextBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.PostCategory
import com.example.communicationbook.network.PostContentBlock
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import android.content.res.ColorStateList // Import ColorStateList

class TeacherPostInputActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTeacherPostInputBinding
    private val apiService = ApiService.create()

    private var teacherId: String? = null
    private var schoolId: String? = null
    private var selectedCategoryId: String? = null

    private val categoriesList = mutableListOf<PostCategory>()

    private lateinit var postContentAdapter: PostContentAdapter
    private val postContentBlocks = mutableListOf<PostContentBlock>()

    companion object {
        private const val TAG = "TeacherPostInputActivity"
        const val TEXT_VIEW_TYPE = 1
        const val IMAGE_VIEW_TYPE = 2
    }

    // Launcher for picking images from gallery/files
    private val pickImageLauncher: ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                uploadImageAndAddBlock(it)
            } ?: run {
                Toast.makeText(this, "Image selection cancelled.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTeacherPostInputBinding.inflate(layoutInflater)
        setContentView(binding.root)

        teacherId = intent.getStringExtra("trID")
        schoolId = intent.getStringExtra("schID")

        if (teacherId == null || schoolId == null) {
            Toast.makeText(this, "Teacher ID or School ID not found. Cannot create post.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Teacher ID ($teacherId) or School ID ($schoolId) is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Teacher ID: $teacherId, School ID: $schoolId for post creation.")

        setupToolbar()
        loadSchoolThemeColor()
        setupCategorySpinner()
        setupContentRecyclerView()
        setupAddButtons()
        setupSubmitButton()

        fetchActivePostCategories(schoolId!!)
    }

    private fun setupToolbar() {
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Create New Post"
    }

    private fun loadSchoolThemeColor() {
        schoolId?.let { id ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val response = apiService.getSchoolDetailsById(id)
                    withContext(Dispatchers.Main) {
                        if (response.isSuccessful) {
                            val schoolDetailsResponse = response.body()
                            if (schoolDetailsResponse?.status == "success" && schoolDetailsResponse.school != null) {
                                val themeColorHex = schoolDetailsResponse.school.themeColor
                                if (!themeColorHex.isNullOrEmpty()) {
                                    try {
                                        val colorInt = Color.parseColor(themeColorHex) // Renamed variable to avoid confusion
                                        binding.toolbarContentLayout.setBackgroundColor(colorInt)
                                        window.statusBarColor = colorInt
                                        // Use ColorStateList.valueOf() for MaterialButton tinting with a single color int
                                        binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(colorInt)
                                        binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(colorInt)
                                        binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(colorInt)
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor) // Renamed variable
                                        binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
                                        binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                        binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                        binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor)
                                    binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
                                    binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                    binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                    binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor)
                                binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
                                binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                                binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor)
                            binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
                            binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                            binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                            binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor)
                        binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
                        binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                        binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                        binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor)
                        binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
                        binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                        binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                        binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            val defaultColorInt = ContextCompat.getColor(this@TeacherPostInputActivity, R.color.defaultSchoolColor)
            binding.toolbarContentLayout.setBackgroundColor(defaultColorInt)
            binding.btnSubmitPost.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
            binding.btnAddTextBlock.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
            binding.btnAddImage.backgroundTintList = ColorStateList.valueOf(defaultColorInt)
        }
    }


    private fun setupCategorySpinner() {
        val autoCompleteTextView = binding.tilCategory.editText as? AutoCompleteTextView
        autoCompleteTextView?.setOnItemClickListener { adapterView, _, position, _ ->
            val selectedCategoryName = adapterView.getItemAtPosition(position).toString()
            val selectedCategory = categoriesList.find { it.catName == selectedCategoryName }
            selectedCategoryId = selectedCategory?.catID
            Log.d(TAG, "Selected Category: $selectedCategoryName (ID: $selectedCategoryId)")
        }
    }

    private fun fetchActivePostCategories(schoolId: String) {
        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.getActivePostCategories(schoolId)
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success" && !apiResponse.categories.isNullOrEmpty()) {
                            categoriesList.clear()
                            categoriesList.addAll(apiResponse.categories)
                            val categoryNames = categoriesList.map { it.catName }
                            val adapter = ArrayAdapter(
                                this@TeacherPostInputActivity,
                                android.R.layout.simple_dropdown_item_1line,
                                categoryNames
                            )
                            (binding.tilCategory.editText as? AutoCompleteTextView)?.setAdapter(adapter)

                            if (categoryNames.isNotEmpty()) {
                                (binding.tilCategory.editText as? AutoCompleteTextView)?.setText(categoryNames[0], false)
                                selectedCategoryId = categoriesList[0].catID
                            } else {
                                Toast.makeText(this@TeacherPostInputActivity, "No active categories found.", Toast.LENGTH_SHORT).show()
                                selectedCategoryId = null
                            }
                            Log.d(TAG, "Active categories loaded: ${categoriesList.size}")

                        } else {
                            Toast.makeText(this@TeacherPostInputActivity, apiResponse?.message ?: "No active categories found for your school.", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to get active categories: ${apiResponse?.message}")
                            selectedCategoryId = null
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@TeacherPostInputActivity, "Error fetching categories: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call failed for active categories: ${response.code()} - $serverMessage")
                        selectedCategoryId = null
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@TeacherPostInputActivity, "Network error: Cannot connect to server to load categories.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception fetching categories: ${e.message}", e)
                    selectedCategoryId = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this@TeacherPostInputActivity, "An unexpected error occurred while fetching categories.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception fetching categories: ${e.message}", e)
                    selectedCategoryId = null
                }
            }
        }
    }

    private fun setupContentRecyclerView() {
        postContentAdapter = PostContentAdapter(
            items = postContentBlocks, // Pass the mutable list directly
            onRemoveBlock = { position ->
                if (position != RecyclerView.NO_POSITION && position < postContentBlocks.size) {
                    postContentBlocks.removeAt(position)
                    postContentAdapter.notifyItemRemoved(position)
                    postContentAdapter.notifyItemRangeChanged(position, postContentBlocks.size) // Update subsequent orders
                    Toast.makeText(this, "Content block removed.", Toast.LENGTH_SHORT).show()
                }
            }
        )
        binding.rvPostContent.apply {
            layoutManager = LinearLayoutManager(this@TeacherPostInputActivity)
            adapter = postContentAdapter
            isNestedScrollingEnabled = false // Important when inside a ScrollView
        }
    }

    private fun setupAddButtons() {
        binding.btnAddTextBlock.setOnClickListener {
            addTextBlock()
        }
        binding.btnAddImage.setOnClickListener {
            // Launch image picker
            pickImageLauncher.launch("image/*") // MIME type for images
        }
    }

    private fun addTextBlock() {
        val newBlock = PostContentBlock(type = "TEXT", content = null, order = 0, localUri = null) // Ensure all constructor params are passed
        postContentBlocks.add(newBlock)
        postContentAdapter.notifyItemInserted(postContentBlocks.size - 1)
        binding.rvPostContent.scrollToPosition(postContentBlocks.size - 1) // Scroll to new block
        Log.d(TAG, "Added new text block. Total blocks: ${postContentBlocks.size}")
    }

    private fun uploadImageAndAddBlock(imageUri: Uri) {
        val imageBlock = PostContentBlock(type = "IMAGE", content = null, order = 0, localUri = imageUri.toString()) // Pass all constructor params
        postContentBlocks.add(imageBlock) // Add a temporary block immediately
        val newBlockPosition = postContentBlocks.size - 1
        postContentAdapter.notifyItemInserted(newBlockPosition)
        binding.rvPostContent.scrollToPosition(newBlockPosition)

        // Show progress on the newly added image block
        val viewHolder = binding.rvPostContent.findViewHolderForAdapterPosition(newBlockPosition)
        if (viewHolder is PostContentAdapter.ImageViewHolder) {
            viewHolder.binding.imageUploadProgressBar.visibility = View.VISIBLE
        }

        var tempFile: File? = null // Declare file variable here so it's accessible in finally
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Convert Uri to File for MultipartBody
                tempFile = uriToFile(imageUri, "upload_image_temp.jpg") // Create a temp file
                if (tempFile == null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@TeacherPostInputActivity, "Failed to prepare image for upload.", Toast.LENGTH_LONG).show()
                        postContentBlocks.removeAt(newBlockPosition) // Remove the temporary block
                        postContentAdapter.notifyItemRemoved(newBlockPosition)
                    }
                    return@launch
                }

                val requestFile = tempFile!!.asRequestBody("image/*".toMediaTypeOrNull())
                val imagePart = MultipartBody.Part.createFormData("image", tempFile!!.name, requestFile)

                val response = apiService.uploadPostImage(imagePart)

                withContext(Dispatchers.Main) {
                    // Hide progress bar regardless of success/failure
                    if (viewHolder is PostContentAdapter.ImageViewHolder) {
                        viewHolder.binding.imageUploadProgressBar.visibility = View.GONE
                    }

                    if (response.isSuccessful) {
                        val uploadResponse = response.body()
                        if (uploadResponse?.status == "success" && !uploadResponse.imageUrl.isNullOrEmpty()) {
                            // Update the PostContentBlock with the remote URL
                            imageBlock.content = uploadResponse.imageUrl
                            postContentAdapter.notifyItemChanged(newBlockPosition) // Update the displayed image
                            Toast.makeText(this@TeacherPostInputActivity, "Image uploaded successfully!", Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Image uploaded: ${uploadResponse.imageUrl}")
                        } else {
                            val message = uploadResponse?.message ?: "Image upload failed."
                            Toast.makeText(this@TeacherPostInputActivity, "Image upload failed: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Image upload API failed: ${response.code()} - $message")
                            // Remove the block if upload failed
                            postContentBlocks.removeAt(newBlockPosition)
                            postContentAdapter.notifyItemRemoved(newBlockPosition)
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error during image upload.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@TeacherPostInputActivity, "Image upload server error: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Image upload HTTP error: ${response.code()} - $serverMessage")
                        // Remove the block if upload failed
                        postContentBlocks.removeAt(newBlockPosition)
                        postContentAdapter.notifyItemRemoved(newBlockPosition)
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    if (viewHolder is PostContentAdapter.ImageViewHolder) {
                        viewHolder.binding.imageUploadProgressBar.visibility = View.GONE
                    }
                    Toast.makeText(this@TeacherPostInputActivity, "Network error during image upload: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception during image upload: ${e.message}", e)
                    postContentBlocks.removeAt(newBlockPosition)
                    postContentAdapter.notifyItemRemoved(newBlockPosition)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (viewHolder is PostContentAdapter.ImageViewHolder) {
                        viewHolder.binding.imageUploadProgressBar.visibility = View.GONE
                    }
                    Toast.makeText(this@TeacherPostInputActivity, "An unexpected error occurred during image upload: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception during image upload: ${e.message}", e)
                    postContentBlocks.removeAt(newBlockPosition)
                    postContentAdapter.notifyItemRemoved(newBlockPosition)
                }
            } finally {
                // Ensure tempFile is deleted regardless of success or failure
                tempFile?.delete()
            }
        }
    }

    // Helper function to convert Uri to File for MultipartBody
    private fun uriToFile(uri: Uri, filename: String): File? {
        return try {
            val inputStream = contentResolver.openInputStream(uri)
            val file = File(cacheDir, filename) // Use app's cache directory
            val outputStream = FileOutputStream(file)
            inputStream?.copyTo(outputStream)
            inputStream?.close()
            outputStream.close()
            file
        } catch (e: Exception) {
            Log.e(TAG, "Error converting URI to file: ${e.message}", e)
            null
        }
    }

    private fun setupSubmitButton() {
        binding.btnSubmitPost.setOnClickListener {
            val postTitle = binding.etPostTitle.text.toString().trim()

            // Validate primary fields
            if (postTitle.isEmpty()) {
                Toast.makeText(this, "Please enter a post title.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (selectedCategoryId == null) {
                Toast.makeText(this, "Please select a category.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (teacherId == null || schoolId == null) {
                Toast.makeText(this, "Missing user or school information. Cannot submit post.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            // Validate content blocks
            if (postContentBlocks.isEmpty()) {
                Toast.makeText(this, "Please add at least one text or image content block.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Ensure all image blocks have been successfully uploaded (content field is not null)
            val pendingUploads = postContentBlocks.any { it.type == "IMAGE" && it.content.isNullOrEmpty() }
            if (pendingUploads) {
                Toast.makeText(this, "Please wait for all images to finish uploading.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            // At this point, all image blocks should have their 'content' field populated with remote URLs.
            createPost(postTitle)
        }
    }

    private fun createPost(postTitle: String) {
        binding.progressBar.visibility = View.VISIBLE
        binding.btnSubmitPost.isEnabled = false
        binding.btnAddTextBlock.isEnabled = false
        binding.btnAddImage.isEnabled = false

        lifecycleScope.launch(Dispatchers.IO) {
            var newPostId: String? = null
            try {
                // Step 1: Create the main post entry
                val postDescSummary = postContentBlocks.firstOrNull { it.type == "TEXT" }?.content?.take(200) ?: "" // Take first 200 chars of first text block as summary
                val createPostResponse = apiService.createPost( // Use the specific response class
                    trID = teacherId!!, // !! because we checked for null earlier
                    catID = selectedCategoryId!!,
                    postTitle = postTitle,
                    postDesc = postDescSummary, // Use a summary from content blocks
                    schID = schoolId!!
                )

                withContext(Dispatchers.Main) {
                    if (createPostResponse.isSuccessful) {
                        val apiResponse = createPostResponse.body()
                        if (apiResponse?.status == "success" && !apiResponse.postID.isNullOrEmpty()) {
                            newPostId = apiResponse.postID
                            Toast.makeText(this@TeacherPostInputActivity, "Main post created. Adding details...", Toast.LENGTH_SHORT).show()
                            Log.i(TAG, "Main post created successfully: ${postTitle}, ID: ${newPostId}")
                        } else {
                            val message = apiResponse?.message ?: "Failed to create main post."
                            Toast.makeText(this@TeacherPostInputActivity, "Error creating main post: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response for main post: ${createPostResponse.code()} - $message")
                            return@withContext // Exit here if main post fails
                        }
                    } else {
                        val errorBody = createPostResponse.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to create main post due to server error.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@TeacherPostInputActivity, "Server Error creating main post: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error creating main post: ${createPostResponse.code()} - $serverMessage")
                        return@withContext // Exit here if main post fails
                    }
                }

                // Step 2: Add post details (text blocks and image references)
                if (newPostId != null) {
                    postContentBlocks.forEachIndexed { index, block ->
                        val detailResponse = apiService.addPostDetail(
                            postID = newPostId!!,
                            pdType = block.type,
                            pdContent = block.content ?: "", // Will be image URL or text
                            pdOrder = index + 1 // Start order from 1
                        )
                        withContext(Dispatchers.Main) {
                            if (!detailResponse.isSuccessful || detailResponse.body()?.status != "success") {
                                val message = detailResponse.body()?.message ?: "Failed to add post detail for type ${block.type} at order ${index + 1}."
                                Toast.makeText(this@TeacherPostInputActivity, "Warning: $message", Toast.LENGTH_LONG).show()
                                Log.e(TAG, "Failed to add post detail. Block Type: ${block.type}, Order: ${index + 1}. Error: ${detailResponse.code()} - ${message}")
                                // Consider not exiting, maybe just log and continue for other details
                            } else {
                                Log.d(TAG, "Added detail block: Type=${block.type}, Order=${index + 1}")
                            }
                        }
                    }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@TeacherPostInputActivity, "Post and all details created successfully!", Toast.LENGTH_LONG).show()
                        clearInputFields()
                        onBackPressedDispatcher.onBackPressed() // Go back to Teacher Dashboard
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@TeacherPostInputActivity, "Network error during post creation: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception creating post: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@TeacherPostInputActivity, "An unexpected error occurred while creating post.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception creating post: ${e.message}", e)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmitPost.isEnabled = true
                    binding.btnAddTextBlock.isEnabled = true
                    binding.btnAddImage.isEnabled = true
                }
            }
        }
    }

    private fun clearInputFields() {
        binding.etPostTitle.text?.clear()
        (binding.tilCategory.editText as? AutoCompleteTextView)?.setText("", false)
        selectedCategoryId = null
        postContentBlocks.clear()
        postContentAdapter.notifyDataSetChanged() // Clear the RecyclerView
        if (categoriesList.isNotEmpty()) {
            (binding.tilCategory.editText as? AutoCompleteTextView)?.setText(categoriesList[0].catName, false)
            selectedCategoryId = categoriesList[0].catID
        }
    }


    // --- RecyclerView Adapter ---
    class PostContentAdapter(
        private val items: MutableList<PostContentBlock>, // Using the activity's list
        private val onRemoveBlock: (Int) -> Unit
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemViewType(position: Int): Int {
            return when (items[position].type) {
                "TEXT" -> TEXT_VIEW_TYPE
                "IMAGE" -> IMAGE_VIEW_TYPE
                else -> throw IllegalArgumentException("Invalid view type at position $position: ${items[position].type}")
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            return when (viewType) {
                TEXT_VIEW_TYPE -> {
                    val binding = ItemPostContentTextBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                    TextViewHolder(binding, items) // Pass items list to ViewHolder
                }
                IMAGE_VIEW_TYPE -> {
                    val binding = ItemPostContentImageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                    ImageViewHolder(binding)
                }
                else -> throw IllegalArgumentException("Unknown view type $viewType")
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (holder.itemViewType) {
                TEXT_VIEW_TYPE -> (holder as TextViewHolder).bind(items[position], position)
                IMAGE_VIEW_TYPE -> (holder as ImageViewHolder).bind(items[position], position)
            }
            // Set remove button listener for both types
            holder.itemView.findViewById<View>(R.id.btn_remove_block)?.setOnClickListener {
                onRemoveBlock(holder.adapterPosition)
            }
        }

        override fun getItemCount(): Int = items.size

        // ViewHolder for Text Blocks
        inner class TextViewHolder(val binding: ItemPostContentTextBinding, private val items: MutableList<PostContentBlock>) : RecyclerView.ViewHolder(binding.root) {
            private var textWatcher: TextWatcher? = null

            fun bind(block: PostContentBlock, position: Int) {
                // Prevent infinite loop by removing/adding TextWatcher
                textWatcher?.let { binding.etContentText.removeTextChangedListener(it) }

                binding.etContentText.setText(block.content)

                textWatcher = object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        // Check if adapterPosition is valid before updating the list
                        if (adapterPosition != RecyclerView.NO_POSITION && adapterPosition < items.size) {
                            items[adapterPosition].content = s.toString()
                        }
                    }
                    override fun afterTextChanged(s: Editable?) {}
                }
                binding.etContentText.addTextChangedListener(textWatcher)

                // The remove button listener is set in onBindViewHolder now
            }
        }

        // ViewHolder for Image Blocks
        inner class ImageViewHolder(val binding: ItemPostContentImageBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(block: PostContentBlock, position: Int) {
                if (block.content.isNullOrEmpty() && !block.localUri.isNullOrEmpty()) {
                    binding.imageUploadProgressBar.visibility = View.VISIBLE
                    Glide.with(itemView.context)
                        .load(Uri.parse(block.localUri))
                        .placeholder(R.drawable.ic_image_placeholder)
                        .error(R.drawable.ic_error)
                        .into(binding.ivUploadedImagePreview)
                } else if (!block.content.isNullOrEmpty()) {
                    binding.imageUploadProgressBar.visibility = View.GONE
                    Glide.with(itemView.context)
                        .load(block.content)
                        .placeholder(R.drawable.ic_image_placeholder)
                        .error(R.drawable.ic_error)
                        .into(binding.ivUploadedImagePreview)
                } else {
                    binding.imageUploadProgressBar.visibility = View.GONE
                    binding.ivUploadedImagePreview.setImageResource(R.drawable.ic_image_placeholder)
                }
                // The remove button listener is set in onBindViewHolder now
            }
        }
    }
}
