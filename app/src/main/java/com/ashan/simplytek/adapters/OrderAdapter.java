package com.ashan.simplytek.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.ashan.simplytek.R;
import com.ashan.simplytek.models.Order;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.OrderViewHolder> {
    private List<Order> orderList;
    private final DecimalFormat currencyFormat = new DecimalFormat("0.00");
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
    private OrderItemClickListener listener;

    public interface OrderItemClickListener {
        void onTrackOrderClicked(Order order);
    }

    public OrderAdapter() {
        this.orderList = new ArrayList<>();
    }

    public OrderAdapter(OrderItemClickListener listener) {
        this.orderList = new ArrayList<>();
        this.listener = listener;
    }

    public void setOrderList(List<Order> orderList) {
        this.orderList = orderList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_order, parent, false);
        return new OrderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        Order order = orderList.get(position);

        // Set basic order details
        holder.orderIdTextView.setText("Order ID: " + order.getOrderId());
        holder.totalAmountTextView.setText("Total: $" + currencyFormat.format(order.getAmount()));

        // Format and set the date from timestamp
        String formattedDate = dateFormat.format(new Date(order.getTimestamp()));
        holder.orderDateTextView.setText("Date: " + formattedDate);

        // Set status with color based on status text
        holder.statusTextView.setText("Status: " + order.getStatus());
        setStatusBackground(holder.statusTextView, order.getStatus());

        // Set address
        String fullAddress = order.getAddress() + ", " + order.getCity() + ", " +
                order.getState() + " " + order.getZipCode();
        holder.addressTextView.setText("Shipping Address: " + fullAddress);

        // Setup products recycler view
        setupProductsRecyclerView(holder, order);

        // Set track order button click listener
        holder.trackOrderButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTrackOrderClicked(order);
            } else {
                Toast.makeText(v.getContext(), "Track order feature coming soon!",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupProductsRecyclerView(OrderViewHolder holder, Order order) {
        Map<String, Order.Product> products = order.getProducts();
        if (products != null && !products.isEmpty()) {
            ProductAdapter productAdapter = new ProductAdapter(new ArrayList<>(products.values()));
            holder.productItemsRecyclerView.setLayoutManager(
                    new LinearLayoutManager(holder.itemView.getContext()));
            holder.productItemsRecyclerView.setAdapter(productAdapter);
        }
    }

    private void setStatusBackground(TextView statusTextView, String status) {
        // Customize background and text color based on status
        if (status != null) {
            switch (status.toLowerCase()) {
                case "delivered":
                    statusTextView.setBackgroundResource(R.drawable.status_delivered_bg);
                    statusTextView.setTextColor(0xFF388E3C); // Green
                    break;
                case "shipped":
                    statusTextView.setBackgroundResource(R.drawable.status_shipped_bg);
                    statusTextView.setTextColor(0xFF1976D2); // Blue
                    break;
                case "processing":
                    statusTextView.setBackgroundResource(R.drawable.status_processing_bg1);
                    statusTextView.setTextColor(0xFF5E35B1); // Purple
                    break;
                case "cancelled":
                    statusTextView.setBackgroundResource(R.drawable.status_cancelled_bg);
                    statusTextView.setTextColor(0xFFD32F2F); // Red
                    break;
                default: // Pending or other status
                    statusTextView.setBackgroundResource(R.drawable.status_background);
                    statusTextView.setTextColor(0xFFEF6C00); // Orange
                    break;
            }
        }
    }

    @Override
    public int getItemCount() {
        return orderList.size();
    }

    static class OrderViewHolder extends RecyclerView.ViewHolder {
        TextView orderIdTextView, orderDateTextView, totalAmountTextView,
                statusTextView, addressTextView;
        RecyclerView productItemsRecyclerView;
        Button trackOrderButton;

        OrderViewHolder(@NonNull View itemView) {
            super(itemView);
            orderIdTextView = itemView.findViewById(R.id.orderIdTextView);
            orderDateTextView = itemView.findViewById(R.id.orderDateTextView);
            totalAmountTextView = itemView.findViewById(R.id.totalAmountTextView);
            statusTextView = itemView.findViewById(R.id.statusTextView);
            addressTextView = itemView.findViewById(R.id.addressTextView);
            productItemsRecyclerView = itemView.findViewById(R.id.productItemsRecyclerView);
            trackOrderButton = itemView.findViewById(R.id.trackOrderButton);
        }
    }

    // Inner adapter class for product items
    private static class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {
        private final List<Order.Product> productList;

        ProductAdapter(List<Order.Product> productList) {
            this.productList = productList;
        }

        @NonNull
        @Override
        public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_products, parent, false);
            return new ProductViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
            Order.Product product = productList.get(position);

            // Set product title
            holder.productTitleTextView.setText(product.getTitle());

            // Set quantity
            holder.productQuantityTextView.setText("× " + product.getQuantity());

            // Set delivery status
            holder.productDeliveryStatusTextView.setText(product.getDeliveryStatus());

            // Load product image using Glide
            if (product.getImageUrl() != null && !product.getImageUrl().isEmpty()) {
                Glide.with(holder.itemView.getContext())
                        .load(product.getImageUrl())
                        .apply(new RequestOptions()

                                .centerCrop())
                        .into(holder.productImageView);
            }
        }

        @Override
        public int getItemCount() {
            return productList.size();
        }

        static class ProductViewHolder extends RecyclerView.ViewHolder {
            TextView productTitleTextView, productQuantityTextView, productDeliveryStatusTextView;
            ImageView productImageView;

            ProductViewHolder(@NonNull View itemView) {
                super(itemView);
                productTitleTextView = itemView.findViewById(R.id.productTitleTextView);
                productQuantityTextView = itemView.findViewById(R.id.productQuantityTextView);
                productDeliveryStatusTextView = itemView.findViewById(R.id.productDeliveryStatusTextView);
                productImageView = itemView.findViewById(R.id.productImageView);
            }
        }
    }
}