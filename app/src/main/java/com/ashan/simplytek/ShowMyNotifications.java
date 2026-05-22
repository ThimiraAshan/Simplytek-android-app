package com.ashan.simplytek;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.ashan.simplytek.models.DatabaseHelper;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ShowMyNotifications extends AppCompatActivity {
    private RecyclerView recyclerView;
    private NotificationAdapter adapter;
    private List<Notification> notificationList;
    private DatabaseReference notificationsRef;
    private String USER_ID;
    private SwipeRefreshLayout swipeRefreshLayout;
    private ProgressBar progressBar;
    private TextView emptyView;
    private Toolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_show_my_notifications);

        // Initialize DatabaseHelper to get userId
        DatabaseHelper databaseHelper = new DatabaseHelper(this);
        USER_ID = databaseHelper.getUserId();
        if (USER_ID == null) {
            Toast.makeText(this, "No user found in database", Toast.LENGTH_SHORT).show();
            USER_ID = "User123"; // Fallback to default if no user is found
        }

        // Initialize UI components
        initializeViews();

        // Set up toolbar
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("My Notifications");
        }

        // Initialize RecyclerView
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        notificationList = new ArrayList<>();
        adapter = new NotificationAdapter(notificationList);
        recyclerView.setAdapter(adapter);

        // Initialize Firebase reference
        notificationsRef = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Notifications")
                .child(USER_ID);

        // Set up swipe to refresh
        swipeRefreshLayout.setOnRefreshListener(this::fetchNotifications);

        // Fetch notifications initially
        fetchNotifications();

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private void initializeViews() {
        toolbar = findViewById(R.id.toolbar);
        recyclerView = findViewById(R.id.notificationRecyclerView);
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        progressBar = findViewById(R.id.progressBar);
        emptyView = findViewById(R.id.emptyView);
    }

    private void fetchNotifications() {
        progressBar.setVisibility(View.VISIBLE);
        emptyView.setVisibility(View.GONE);
        swipeRefreshLayout.setRefreshing(true);

        notificationsRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                notificationList.clear();
                for (DataSnapshot dataSnapshot : snapshot.getChildren()) {
                    Notification notification = dataSnapshot.getValue(Notification.class);
                    if (notification != null) {
                        notificationList.add(notification);
                    }
                }
                adapter.notifyDataSetChanged();

                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);

                if (notificationList.isEmpty()) {
                    emptyView.setText("No notifications found");
                    emptyView.setVisibility(View.VISIBLE);
                } else {
                    emptyView.setVisibility(View.GONE);
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                progressBar.setVisibility(View.GONE);
                swipeRefreshLayout.setRefreshing(false);
                emptyView.setText("Error loading notifications");
                emptyView.setVisibility(View.VISIBLE);
                Toast.makeText(ShowMyNotifications.this, "Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                Log.e("ShowMyNotifications", "Firebase error: " + error.getMessage());
            }
        });
    }

    // Handle back button in toolbar
    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    // Method to mark notification as read
    private void markNotificationAsRead(Notification notification, int position) {
        if (!notification.isRead()) {
            notificationsRef.child(notification.getNotificationId())
                    .child("isRead")
                    .setValue(true)
                    .addOnSuccessListener(aVoid -> {
                        notification.setRead(true);
                        adapter.notifyItemChanged(position);
                        Log.d("ShowMyNotifications", "Notification marked as read: " + notification.getNotificationId());
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(ShowMyNotifications.this, "Failed to mark as read: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        Log.e("ShowMyNotifications", "Error marking notification as read: " + e.getMessage());
                    });
        }
    }

    // Notification model class
    public static class Notification {
        private String notificationId;
        private String title;
        private String message;
        private long timestamp;
        private boolean isRead;
        private String type;
        private String orderId;

        public Notification() {} // Default constructor required for Firebase

        // Getters
        public String getNotificationId() { return notificationId; }
        public String getTitle() { return title; }
        public String getMessage() { return message; }
        public long getTimestamp() { return timestamp; }
        public boolean isRead() { return isRead; }
        public String getType() { return type; }
        public String getOrderId() { return orderId; }

        // Setters
        public void setNotificationId(String notificationId) { this.notificationId = notificationId; }
        public void setTitle(String title) { this.title = title; }
        public void setMessage(String message) { this.message = message; }
        public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
        public void setRead(boolean read) { this.isRead = read; }
        public void setType(String type) { this.type = type; }
        public void setOrderId(String orderId) { this.orderId = orderId; }
    }

    // RecyclerView Adapter
    private class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {
        private List<Notification> notifications;

        public NotificationAdapter(List<Notification> notifications) {
            this.notifications = notifications;
        }

        @Override
        public NotificationViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_notification, parent, false);
            return new NotificationViewHolder(view);
        }

        @Override
        public void onBindViewHolder(NotificationViewHolder holder, int position) {
            Notification notification = notifications.get(position);
            holder.titleTextView.setText(notification.getTitle());
            holder.messageTextView.setText(notification.getMessage());
            holder.timestampTextView.setText(new SimpleDateFormat("dd/MM/yyyy HH:mm")
                    .format(new Date(notification.getTimestamp())));
            holder.itemView.setBackgroundColor(notification.isRead() ?
                    getResources().getColor(android.R.color.white) :
                    getResources().getColor(R.color.light_cyan));

            // Add click listener
            holder.itemView.setOnClickListener(v -> {
                markNotificationAsRead(notification, position);
            });
        }

        @Override
        public int getItemCount() {
            return notifications.size();
        }

        class NotificationViewHolder extends RecyclerView.ViewHolder {
            TextView titleTextView, messageTextView, timestampTextView;

            NotificationViewHolder(View itemView) {
                super(itemView);
                titleTextView = itemView.findViewById(R.id.notificationTitle);
                messageTextView = itemView.findViewById(R.id.notificationMessage);
                timestampTextView = itemView.findViewById(R.id.notificationTimestamp);
            }
        }
    }
}