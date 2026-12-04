package com.example.macro.ui

import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.recyclerview.widget.RecyclerView
import com.example.macro.R
import com.example.macro.model.WordItem
import com.google.android.material.textfield.TextInputEditText

class WordAdapter(
    private val items: MutableList<WordItem>,
) : RecyclerView.Adapter<WordAdapter.WordViewHolder>() {

    class WordViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val etEnglish: TextInputEditText = itemView.findViewById(R.id.etEnglish)
        val etKorean: TextInputEditText = itemView.findViewById(R.id.etKorean)
        val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)

        var engWatcher: TextWatcher? = null
        var korWatcher: TextWatcher? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WordViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_word_edit, parent, false)
        return WordViewHolder(view)
    }

    @Suppress("DEPRECATION")
    override fun onBindViewHolder(holder: WordViewHolder, position: Int) {
        val item = items[position]

        holder.engWatcher?.let { holder.etEnglish.removeTextChangedListener(it) }
        holder.korWatcher?.let { holder.etKorean.removeTextChangedListener(it) }

        holder.etEnglish.setText(item.english)
        holder.etKorean.setText(item.korean)

        val newEngWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val adapterPos = holder.adapterPosition
                if (adapterPos != RecyclerView.NO_POSITION) {
                    items[adapterPos].english = s?.toString() ?: ""
                }
            }
        }

        val newKorWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val adapterPos = holder.adapterPosition
                if (adapterPos != RecyclerView.NO_POSITION) {
                    items[adapterPos].korean = s?.toString() ?: ""
                }
            }
        }

        holder.etEnglish.addTextChangedListener(newEngWatcher)
        holder.etKorean.addTextChangedListener(newKorWatcher)
        holder.engWatcher = newEngWatcher
        holder.korWatcher = newKorWatcher

        holder.btnDelete.setOnClickListener {
            val adapterPos = holder.adapterPosition
            if (adapterPos != RecyclerView.NO_POSITION) {
                items.removeAt(adapterPos)
                notifyItemRemoved(adapterPos)
            }
        }
    }

    override fun getItemCount(): Int = items.size

    fun getItems(): List<WordItem> = items

    fun addItem(item: WordItem = WordItem("", "")) {
        items.add(item)
        notifyItemInserted(items.size - 1)
    }

    @Suppress("NotifyDataSetChanged")
    fun setItems(newItems: List<WordItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }
}
