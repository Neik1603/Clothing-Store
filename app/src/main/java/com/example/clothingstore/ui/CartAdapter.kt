package com.example.clothingstore.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.clothingstore.databinding.ItemCartLineBinding

class CartAdapter(
    private val onPlus: (CartLine) -> Unit,
    private val onMinus: (CartLine) -> Unit
) : ListAdapter<CartLine, CartAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<CartLine>() {
        override fun areItemsTheSame(a: CartLine, b: CartLine) = a.product.id == b.product.id
        override fun areContentsTheSame(a: CartLine, b: CartLine) = a == b
    }

    inner class VH(val b: ItemCartLineBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemCartLineBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val l = getItem(position)
        holder.b.apply {
            tvName.text = l.product.name
            tvDetail.text = "Size ${l.product.size} • ${l.product.color}"
            tvLine.text = "${Money.format(l.product.price)} × ${l.qty} = " +
                    Money.format(l.product.price * l.qty)
            tvQty.text = l.qty.toString()
            ImageStore.loadProduct(ivImage, l.product, 128)
            btnPlus.setOnClickListener { onPlus(l) }
            btnMinus.setOnClickListener { onMinus(l) }
        }
    }
}