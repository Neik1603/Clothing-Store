package com.example.clothingstore.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.clothingstore.R
import com.example.clothingstore.data.Product
import com.example.clothingstore.databinding.ItemProductBinding

class ProductAdapter(
    private val onRestock: (Product) -> Unit,
    private val onEdit: (Product) -> Unit,
    private val onDelete: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.VH>(Diff) {

    object Diff : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(a: Product, b: Product) = a.id == b.id
        override fun areContentsTheSame(a: Product, b: Product) = a == b
    }

    inner class VH(val b: ItemProductBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = getItem(position)
        holder.b.apply {
            tvName.text = p.name
            tvTagCategory.text = p.category
            tvTagSize.text = "Size ${p.size}"
            tvTagColor.text = p.color
            tvPrice.text = Money.format(p.price)
            tvCost.text = "Nhập: ${Money.format(p.costPrice)}"

            val out = p.quantity <= 0
            tvQty.text = if (out) "Hết hàng" else "Tồn: ${p.quantity}"
            val low = p.quantity <= LOW_STOCK
            tvQty.setBackgroundResource(if (low) R.drawable.bg_pill_out else R.drawable.bg_pill_ok)
            tvQty.setTextColor(
                if (low) 0xFFE5484D.toInt()
                else 0xFF2BB5A8.toInt()
            )
            ImageStore.loadProduct(ivImage, p)

            btnRestock.setOnClickListener { onRestock(p) }
            btnEdit.setOnClickListener { onEdit(p) }
            btnDelete.setOnClickListener { onDelete(p) }
        }
    }
}
