package com.example.communicationbook // Adjust package name if you create an 'adapters' subpackage

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ItemSocialPostDetailImageBinding
import com.example.communicationbook.databinding.ItemSocialPostDetailTextBinding
import com.example.communicationbook.network.FetchedPostDetail

class SocialPostDetailAdapter(private var details: MutableList<FetchedPostDetail>) : // CHANGED to MutableList
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val TEXT_DETAIL_VIEW_TYPE = 1
        const val IMAGE_DETAIL_VIEW_TYPE = 2
    }

    // Public method to update the data for the inner adapter
    fun updateDetails(newDetails: List<FetchedPostDetail>) {
        this.details.clear()
        this.details.addAll(newDetails)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (details[position].pdType) {
            "TEXT" -> TEXT_DETAIL_VIEW_TYPE
            "IMAGE" -> IMAGE_DETAIL_VIEW_TYPE
            else -> throw IllegalArgumentException("Unknown detail type: ${details[position].pdType}")
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            TEXT_DETAIL_VIEW_TYPE -> {
                val binding = ItemSocialPostDetailTextBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                TextDetailViewHolder(binding)
            }
            IMAGE_DETAIL_VIEW_TYPE -> {
                val binding = ItemSocialPostDetailImageBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                ImageDetailViewHolder(binding)
            }
            else -> throw IllegalArgumentException("Invalid view type")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder.itemViewType) {
            TEXT_DETAIL_VIEW_TYPE -> (holder as TextDetailViewHolder).bind(details[position])
            IMAGE_DETAIL_VIEW_TYPE -> (holder as ImageDetailViewHolder).bind(details[position])
        }
    }

    override fun getItemCount(): Int = details.size

    // ViewHolder for Text content blocks
    class TextDetailViewHolder(private val binding: ItemSocialPostDetailTextBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(detail: FetchedPostDetail) {
            binding.tvDetailTextContent.text = detail.pdContent
        }
    }

    // ViewHolder for Image content blocks
    class ImageDetailViewHolder(private val binding: ItemSocialPostDetailImageBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(detail: FetchedPostDetail) {
            // Use Glide to load the image from the URL
            Glide.with(itemView.context)
                .load(detail.pdContent) // pdContent contains the image URL
                .placeholder(R.drawable.ic_image_placeholder) // Fallback placeholder
                .error(R.drawable.ic_error) // Error drawable if loading fails
                .into(binding.ivDetailImageContent)
        }
    }
}
