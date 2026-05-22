package com.ashan.simplytek.adapters;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.ashan.simplytek.ProductDetailActivity;
import com.ashan.simplytek.R;
import com.ashan.simplytek.models.Product;

import java.util.List;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {

    private final Context context;
    private List<Product> productList;

    public ProductAdapter(Context context, List<Product> productList) {
        this.context = context;
        this.productList = productList;
    }

    public void updateProducts(List<Product> productList) {
        this.productList = productList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_product, parent, false);
        return new ProductViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        Product product = productList.get(position);
        holder.productTitle.setText(product.getTitle());
        holder.productPrice.setText("$" + product.getPrice());
        holder.productCategory.setText(product.getCategory());

        // Set delivery fee if available
        // Set delivery fee if available
        if (product.getDeliveryFee() > 0) {
            holder.deliveryFee.setText("+ $" + product.getDeliveryFee() + " delivery");
            holder.deliveryFee.setVisibility(View.VISIBLE);
        } else {
            holder.deliveryFee.setVisibility(View.GONE);
        }

        // Set quantity
        if (product.getQuantity() > 0) {
            holder.productQuantity.setText(product.getQuantity() + " in stock");
            // Change text color based on stock level
            if (product.getQuantity() < 5) {
                holder.productQuantity.setTextColor(context.getResources().getColor(android.R.color.holo_red_dark));
            } else {
                holder.productQuantity.setTextColor(context.getResources().getColor(android.R.color.darker_gray));
            }
        } else {
            holder.productQuantity.setText("Out of stock");
            holder.productQuantity.setTextColor(context.getResources().getColor(android.R.color.holo_red_dark));
        }

        // Load image from URL using Glide
        Glide.with(context)
                .load(product.getImageUrl())
                .into(holder.productImage);

        // Navigate to ProductDetailActivity on click
        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, ProductDetailActivity.class);
            intent.putExtra("PRODUCT_ID", product.getId());
            intent.putExtra("CATEGORY", product.getCategory());
            context.startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return productList.size();
    }

    public static class ProductViewHolder extends RecyclerView.ViewHolder {
        TextView productTitle, productPrice, productCategory, deliveryFee, productQuantity;
        ImageView productImage;

        public ProductViewHolder(@NonNull View itemView) {
            super(itemView);
            productTitle = itemView.findViewById(R.id.productTitle);
            productPrice = itemView.findViewById(R.id.productPrice);
            productCategory = itemView.findViewById(R.id.productCategory);
            deliveryFee = itemView.findViewById(R.id.deliveryFee);
            productQuantity = itemView.findViewById(R.id.productQuantity);
            productImage = itemView.findViewById(R.id.productImage);
        }
    }
}