package com.ashan.simplytek;

import static com.ashan.simplytek.R.layout.activity_home;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.bumptech.glide.Glide;
import com.ashan.simplytek.adapters.BannerAdapter;
import com.ashan.simplytek.adapters.ProductAdapter;
import com.ashan.simplytek.models.DatabaseHelper;
import com.ashan.simplytek.repository.FirebaseRepository;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class HomeActivity extends AppCompatActivity {
    private DatabaseHelper databaseHelper;
    private ProductAdapter productAdapter;
    private FirebaseAuth auth;
    private final FirebaseRepository firebaseRepository = new FirebaseRepository();

    private DatabaseReference usersReference;
    String USER_ID;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(activity_home);
        auth = FirebaseAuth.getInstance();

        ImageButton logoutButton = findViewById(R.id.logoutButton);
        logoutButton.setOnClickListener(v -> logout());

        ImageButton notificationbutton = findViewById(R.id.notificationButton);
        notificationbutton.setOnClickListener(view -> {

            Intent intent = new Intent(this, ShowMyNotifications.class);
            startActivity(intent);

        });

        // Initialize DatabaseHelper and fetch USER_ID
        databaseHelper = new DatabaseHelper(this);

        USER_ID = databaseHelper.getUserId();

        if (USER_ID == null) {
            Toast.makeText(this, "No user found in database", Toast.LENGTH_SHORT).show();
        }else{
            // Initialize Firebase references
            usersReference = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                    .getReference("Users");
            // Fetch and populate user details from Firebase
            fetchUserDetails();
        }




        // ✅ Setup Banner Slider
        List<Integer> banners = new ArrayList<>();
        banners.add(R.drawable.roundcorder2);
        banners.add(R.drawable.roundcorner);
        ViewPager2 bannerViewPager = findViewById(R.id.bannerViewPager);
        bannerViewPager.setAdapter(new BannerAdapter(this, banners));

        // ✅ Setup Featured Products RecyclerView
        RecyclerView featuredList = findViewById(R.id.featuredList);
        productAdapter = new ProductAdapter(this, new ArrayList<>());
        featuredList.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        featuredList.setAdapter(productAdapter);
        fetchProducts();

        // ✅ Bottom Navigation Handling
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigationView);
        bottomNavigationView.setOnItemSelectedListener(new BottomNavigationView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                return handleNavigation(item);
            }
        });

    }

    private boolean handleNavigation(@NonNull MenuItem item) {
        Class<?> activity = null;
        int itemId = item.getItemId();

        if (itemId == R.id.nav_home) {
            return true; // Already in Home
        } else if (itemId == R.id.nav_cart) {
            activity = CartActivity.class;
        } else if (itemId == R.id.nav_wishlist) {
            activity = WishlistActivity.class;
        }else if (itemId == R.id.nav_profile) {
            activity = UserProfileActivity.class;
        }

        if (activity != null) {
            startActivity(new Intent(this, activity));
        }
        return false;
    }

    // ✅ Fetch products from Firebase
    private void fetchProducts() {
        firebaseRepository.fetchProducts(products -> {
            if (products != null) {
                runOnUiThread(() -> productAdapter.updateProducts(products));
            }
        });
    }

    private void fetchUserDetails() {
        usersReference.child(USER_ID).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String firstName = snapshot.child("firstName").getValue(String.class);
                    String lastName = snapshot.child("lastName").getValue(String.class);
                    String image = snapshot.child("profilePictureUrl").getValue(String.class);
                    String email = snapshot.child("email").getValue(String.class);

                    // Update UI with fetched data
                    TextView userNameTextView = findViewById(R.id.userName);
                    TextView userEmailTextView = findViewById(R.id.userEmail);
                    ShapeableImageView userProfileImageView = findViewById(R.id.userProfileImage);

                    // Set the name (combining first and last name)
                    String fullName = firstName + " " + lastName;
                    userNameTextView.setText(fullName);

                    // Set the email
                    userEmailTextView.setText(email);

                    // Load profile image using Glide (you'll need to add this dependency)
                    if (image != null && !image.isEmpty()) {
                        Glide.with(HomeActivity.this)
                                .load(image)
                                .placeholder(R.drawable.baseline_account_circle_24)
                                .error(R.drawable.baseline_account_circle_24)
                                .into(userProfileImageView);
                    }

                    Log.i("userdata", firstName + " " + lastName + " " + image + " " + email);
                } else {
                    Toast.makeText(HomeActivity.this, "User not found in Firebase", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
               // Toast.makeText(HomeActivity.this, "Firebase error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void logout() {
        // Sign out from Firebase Authentication
        auth.signOut();

        // Clear local user data from SQLite
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        dbHelper.deleteAllUsers();

        // Navigate back to LoginActivity and clear the activity stack
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}