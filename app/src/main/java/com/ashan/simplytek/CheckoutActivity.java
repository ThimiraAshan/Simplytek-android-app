package com.ashan.simplytek;

import static android.content.ContentValues.TAG;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.NotificationCompat;

import com.ashan.simplytek.models.CartItem;
import com.ashan.simplytek.models.DatabaseHelper;

import com.ashan.simplytek.repository.FirebaseCartRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import lk.payhere.androidsdk.PHConfigs;
import lk.payhere.androidsdk.PHConstants;
import lk.payhere.androidsdk.PHMainActivity;
import lk.payhere.androidsdk.PHResponse;
import lk.payhere.androidsdk.model.InitRequest;
import lk.payhere.androidsdk.model.StatusResponse;

public class CheckoutActivity extends AppCompatActivity {

    // UI Components
    private String USER_ID; // Replace with actual user ID

    private String firstName,lastName,address,city,state,zipCode,phone,email;
    private TextView subtotalTextView;
    private TextView deliveryFeeTextView;
    private TextView taxTextView;
    private TextView totalTextView;
    private TextInputLayout nameLayout;
    private TextInputEditText nameInput;
    private TextInputLayout addressLayout;
    private TextInputEditText addressInput;
    private TextInputLayout cityLayout;
    private TextInputEditText cityInput;
    private TextInputLayout stateLayout;
    private TextInputEditText stateInput;
    private TextInputLayout zipCodeLayout;
    private TextInputEditText zipCodeInput;
    private TextInputLayout phoneLayout;
    private TextInputEditText phoneInput;
    private RadioGroup paymentMethodGroup;
    private MaterialButton placeOrderButton;
    private View loadingOverlay;
    private static final int PAYHERE_REQUEST = 11001;
    // Order details
    private double subtotal;
    private double deliveryFee;
    private double tax;
    private double total;

    private DatabaseHelper databaseHelper;
    // Firebase
    // Add these constants
    private static final String CHANNEL_ID = "OrderNotifications";
    private static final int NOTIFICATION_ID = 1001;
    private static final String SELLER_CHANNEL_ID = "SellerOrderNotifications";
    private static final int SELLER_NOTIFICATION_ID_BASE = 2000; // Different base ID for sellers

    private FirebaseCartRepository cartRepository;
    private DatabaseReference usersReference;

    // Formatting
    private final DecimalFormat currencyFormat = new DecimalFormat("0.00");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_checkout);

        createSellerNotificationChannel(); // For sellers
        createNotificationChannel();
        //Initialize DatabaseHelper
        databaseHelper = new DatabaseHelper(this);
        // Fetch userId from SQLite
        USER_ID = databaseHelper.getUserId();
        if (USER_ID == null) {
            Toast.makeText(this, "No user found in database", Toast.LENGTH_SHORT).show();
            USER_ID = "User123"; // Fallback to default if no user is found
        }

        // Initialize Firebase references
        usersReference = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Users");
        // Initialize Firebase repository
        cartRepository = new FirebaseCartRepository(USER_ID);

        // Initialize UI components
        initializeViews();

        // Set up toolbar
        setupToolbar();

        // Get order details from intent
        getOrderDetailsFromIntent();

        // Display order summary
        displayOrderSummary();

        // Set up listeners
        setupListeners();

        // Fetch and populate user details from Firebase
        fetchUserDetails();
    }

    private void initializeViews() {
        subtotalTextView = findViewById(R.id.subtotalTextView);
        deliveryFeeTextView = findViewById(R.id.deliveryFeeTextView);
        taxTextView = findViewById(R.id.taxTextView);
        totalTextView = findViewById(R.id.totalTextView);

        nameLayout = findViewById(R.id.nameLayout);
        nameInput = findViewById(R.id.nameInput);
        addressLayout = findViewById(R.id.addressLayout);
        addressInput = findViewById(R.id.addressInput);
        cityLayout = findViewById(R.id.cityLayout);
        cityInput = findViewById(R.id.cityInput);
        stateLayout = findViewById(R.id.stateLayout);
        stateInput = findViewById(R.id.stateInput);
        zipCodeLayout = findViewById(R.id.zipCodeLayout);
        zipCodeInput = findViewById(R.id.zipCodeInput);
        phoneLayout = findViewById(R.id.phoneLayout);
        phoneInput = findViewById(R.id.phoneInput);

        paymentMethodGroup = findViewById(R.id.paymentMethodGroup);
        placeOrderButton = findViewById(R.id.placeOrderButton);
        loadingOverlay = findViewById(R.id.loadingOverlay);
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
            getSupportActionBar().setTitle(R.string.checkout);
        }
    }

    private void getOrderDetailsFromIntent() {
        Bundle extras = getIntent().getExtras();
        if (extras != null) {
            subtotal = extras.getDouble("SUBTOTAL", 0);
            deliveryFee = extras.getDouble("DELIVERY_FEE", 0);
            tax = extras.getDouble("TAX", 0);
            total = extras.getDouble("TOTAL", 0);
        }
    }

    private void displayOrderSummary() {
        subtotalTextView.setText(getString(R.string.currency_format,
                getString(R.string.currency_symbol), currencyFormat.format(subtotal)));
        deliveryFeeTextView.setText(getString(R.string.currency_format,
                getString(R.string.currency_symbol), currencyFormat.format(deliveryFee)));
        taxTextView.setText(getString(R.string.currency_format,
                getString(R.string.currency_symbol), currencyFormat.format(tax)));
        totalTextView.setText(getString(R.string.currency_format,
                getString(R.string.currency_symbol), currencyFormat.format(total)));
    }

    private void setupListeners() {
        placeOrderButton.setOnClickListener(v -> validateAndPlaceOrder());
    }

    private void fetchUserDetails() {
        showLoading(true);
        usersReference.child(USER_ID).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                showLoading(false);
                if (snapshot.exists()) {
                    firstName = snapshot.child("firstName").getValue(String.class);
                    lastName = snapshot.child("lastName").getValue(String.class);
                    address = snapshot.child("address").getValue(String.class);
                    city = snapshot.child("city").getValue(String.class);
                    state = snapshot.child("state").getValue(String.class);
                    zipCode = snapshot.child("zipCode").getValue(String.class);
                    phone = snapshot.child("phone").getValue(String.class);
                    email = snapshot.child("email").getValue(String.class);
                    Boolean isBlocked = snapshot.child("isBlocked").getValue(Boolean.class);



                    // Populate UI with fetched data
                    if (firstName != null && lastName != null) {
                        nameInput.setText(firstName + " " + lastName);
                    }
                    if (address != null) {
                        addressInput.setText(address);
                    }
                    if (city != null) {
                        cityInput.setText(city);
                    }
                    if (state != null) {
                        stateInput.setText(state);
                    }
                    if (zipCode != null) {
                        zipCodeInput.setText(zipCode);
                    }
                    if (phone != null) {
                        phoneInput.setText(phone);
                    }


                    if (isBlocked != null && isBlocked) {
                        placeOrderButton.setEnabled(false);
                        Toast.makeText(CheckoutActivity.this, "Your account is blocked. Cannot place order.", Toast.LENGTH_LONG).show();
                    }
                } else {
                    Toast.makeText(CheckoutActivity.this, "User not found in Firebase", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                showLoading(false);
                Toast.makeText(CheckoutActivity.this, "Firebase error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void validateAndPlaceOrder() {
        // Reset errors
        nameLayout.setError(null);
        addressLayout.setError(null);
        cityLayout.setError(null);
        stateLayout.setError(null);
        zipCodeLayout.setError(null);
        phoneLayout.setError(null);

        // Get input values
        String name = nameInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String city = cityInput.getText().toString().trim();
        String state = stateInput.getText().toString().trim();
        String zipCode = zipCodeInput.getText().toString().trim();
        String phone = phoneInput.getText().toString().trim();

        // Validate inputs
        boolean isValid = true;

        if (name.isEmpty()) {
            nameLayout.setError(getString(R.string.error_field_required));
            isValid = false;
        }

        if (address.isEmpty()) {
            addressLayout.setError(getString(R.string.error_field_required));
            isValid = false;
        }

        if (city.isEmpty()) {
            cityLayout.setError(getString(R.string.error_field_required));
            isValid = false;
        }

        if (state.isEmpty()) {
            stateLayout.setError(getString(R.string.error_field_required));
            isValid = false;
        }

        if (zipCode.isEmpty()) {
            zipCodeLayout.setError(getString(R.string.error_field_required));
            isValid = false;
        } else if (!zipCode.matches("\\d{5}(-\\d{4})?")) {
            zipCodeLayout.setError(getString(R.string.error_invalid_zip));
            isValid = false;
        }

        if (phone.isEmpty()) {
            phoneLayout.setError(getString(R.string.error_field_required));
            isValid = false;
        } else if (!phone.matches("\\d{10}")) {
            phoneLayout.setError(getString(R.string.error_invalid_phone));
            isValid = false;
        }

        // Check if payment method is selected
        int selectedPaymentId = paymentMethodGroup.getCheckedRadioButtonId();
        if (selectedPaymentId == -1) {
            Toast.makeText(this, R.string.error_select_payment, Toast.LENGTH_SHORT).show();
            isValid = false;
        }

        // If all inputs are valid, place order
        if (isValid) {
            // Get selected payment method
            RadioButton selectedPayment = findViewById(selectedPaymentId);
            String paymentMethod = selectedPayment.getText().toString();


           placeOrder(name, address, city, state, zipCode, phone, paymentMethod);
        }
    }

//    private void placeOrder(String name, String address, String city, String state,
//                            String zipCode, String phone, String paymentMethod) {
//        showLoading(true);
//
//        // In a real app, you would create an order in the database here
//        // For this example, we'll just clear the cart and show a success message
//
//        cartRepository.clearCart(new FirebaseCartRepository.CartOperationCallback() {
//            @Override
//            public void onComplete(boolean success, String message) {
//                showLoading(false);
//
//                if (success) {
//                    showOrderConfirmationDialog();
//                } else {
//                    Toast.makeText(CheckoutActivity.this,
//                            getString(R.string.error_processing_order, message),
//                            Toast.LENGTH_SHORT).show();
//                }
//            }
//        });
//    }

    private void placeOrder(String name, String address, String city, String state,
                            String zipCode, String phone, String paymentMethod) {
        showLoading(true);

        switch (paymentMethod.toLowerCase()) {
            case "cash on delivery":
                String orderId = savePaymentDetails("cash on delivery", name, address, city, state, zipCode, phone);
                if (orderId != null) {
                    clearCartAfterOrder(orderId); // Pass the orderId
                } else {
                    showLoading(false);
                    Toast.makeText(this, "Failed to generate order ID", Toast.LENGTH_SHORT).show();
                }
                break;

            case "credit card":
                processCreditCardPayment(name, address, city, state, zipCode, phone);
                break;

            default:
                showLoading(false);
                Toast.makeText(CheckoutActivity.this, "Unsupported payment method: " + paymentMethod, Toast.LENGTH_SHORT).show();
                break;
        }
    }
    private void processCreditCardPayment(String name, String address, String city, String state, String zipCode, String phone) {

                    InitRequest req = new InitRequest();
                    req.setMerchantId("1221490");       // Merchant ID
                    req.setCurrency("USD");             // Currency code LKR/USD/GBP/EUR/AUD
                    req.setAmount(total);             // Final Amount to be charged
                    req.setOrderId(UUID.randomUUID().toString());        // Unique Reference ID
                    req.setItemsDescription("Product Payment");  // Item description title

                    req.getCustomer().setFirstName(firstName);
                    req.getCustomer().setLastName(lastName);
                    req.getCustomer().setEmail(email);
                    req.getCustomer().setPhone(phone);
                    req.getCustomer().getAddress().setAddress(address);
                    req.getCustomer().getAddress().setCity(city);
                    req.getCustomer().getAddress().setCountry("Sri Lanka");


                    Intent intent = new Intent(this, PHMainActivity.class);
                    intent.putExtra(PHConstants.INTENT_EXTRA_DATA, req);
                    PHConfigs.setBaseUrl(PHConfigs.SANDBOX_URL);
                    startActivityForResult(intent, PAYHERE_REQUEST); //unique request ID e.g. "11001"

    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PAYHERE_REQUEST && data != null && data.hasExtra(PHConstants.INTENT_EXTRA_RESULT)) {
            PHResponse<StatusResponse> response = (PHResponse<StatusResponse>) data.getSerializableExtra(PHConstants.INTENT_EXTRA_RESULT);

            String msg;
            if (response == null) {
                msg = "Result: No response";
            } else {
                if (resultCode == Activity.RESULT_OK) {
                    if (response.isSuccess()) {
                        msg = "Payment Successful: " + response.getData().toString();
                        String name = nameInput.getText().toString().trim();
                        String address = addressInput.getText().toString().trim();
                        String city = cityInput.getText().toString().trim();
                        String state = stateInput.getText().toString().trim();
                        String zipCode = zipCodeInput.getText().toString().trim();
                        String phone = phoneInput.getText().toString().trim();
                        String orderId = savePaymentDetails("credit card", name, address, city, state, zipCode, phone);
                        if (orderId != null) {
                            clearCartAfterOrder(orderId); // Pass the orderId
                        } else {
                            showLoading(false);
                            Toast.makeText(this, "Failed to generate order ID", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        msg = "Payment Failed: " + response.toString();
                        showLoading(false);
                    }
                } else if (resultCode == Activity.RESULT_CANCELED) {
                    msg = "User canceled the payment request";
                    showLoading(false);
                } else {
                    msg = "Unexpected result code: " + resultCode;
                    showLoading(false);
                }
            }

            Log.i(TAG, msg);
        }
    }
    // Modified savePaymentDetails to include seller notifications
    private String savePaymentDetails(String paymentMethod, String name, String address, String city, String state, String zipCode, String phone) {
        DatabaseReference ordersRef = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Orders");
        DatabaseReference cartRef = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Carts").child(USER_ID);
        DatabaseReference productsRef = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Products");
        DatabaseReference notificationsRef = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Notifications");

        String orderId = ordersRef.push().getKey();
        if (orderId == null) {
            return null;
        }

        showLoading(true);

        cartRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<CartItem> cartItems = new ArrayList<>();
                Map<String, Object> productsMap = new HashMap<>();
                Map<String, List<CartItem>> sellerItemsMap = new HashMap<>(); // Group items by seller

                // Populate cart items and group by seller
                for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                    CartItem item = itemSnapshot.getValue(CartItem.class);
                    if (item != null) {
                        item.setId(itemSnapshot.getKey());
                        cartItems.add(item);

                        Map<String, Object> productDetails = new HashMap<>();
                        productDetails.put("title", item.getTitle());
                        productDetails.put("price", item.getPrice());
                        productDetails.put("quantity", item.getQuantity());
                        productDetails.put("deliveryFee", item.getDeliveryFee());
                        productDetails.put("imageUrl", item.getImageUrl());
                        productDetails.put("sellerId", item.getSellerId());
                        productDetails.put("sellerName", item.getSellerName());
                        productDetails.put("deliveryStatus", "Pending");
                        productsMap.put(item.getId(), productDetails);

                        // Group items by sellerId
                        sellerItemsMap.computeIfAbsent(item.getSellerId(), k -> new ArrayList<>()).add(item);
                    }
                }

                if (cartItems.isEmpty()) {
                    showLoading(false);
                    showOrderConfirmationDialog();
                    return;
                }

                // Prepare order data
                Map<String, Object> orderData = new HashMap<>();
                orderData.put("orderId", orderId);
                orderData.put("userId", USER_ID);
                orderData.put("paymentMethod", paymentMethod);
                orderData.put("amount", total);
                orderData.put("status", "Pending");
                orderData.put("address", address);
                orderData.put("city", city);
                orderData.put("state", state);
                orderData.put("zipCode", zipCode);
                orderData.put("phone", phone);
                orderData.put("timestamp", System.currentTimeMillis());
                orderData.put("products", productsMap);

                // Save order to Firebase
                ordersRef.child(orderId).setValue(orderData)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                Log.d("CheckoutActivity", "Order saved successfully with products: " + orderId);
                                updateProductQuantities(productsRef, cartItems);
                                saveSellerNotifications(notificationsRef, orderId, sellerItemsMap); // Save seller notifications
                            } else {
                                showLoading(false);
                                Log.e("CheckoutActivity", "Failed to save order: " + task.getException().getMessage());
                                Toast.makeText(CheckoutActivity.this, "Error saving order", Toast.LENGTH_SHORT).show();
                            }
                        });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showLoading(false);
                Log.e("CheckoutActivity", "Failed to fetch cart items: " + error.getMessage());
            }
        });

        return orderId;
    }

    // New method to save seller notifications
    private void saveSellerNotifications(DatabaseReference notificationsRef, String orderId, Map<String, List<CartItem>> sellerItemsMap) {
        int notificationCounter = 0;
        for (Map.Entry<String, List<CartItem>> entry : sellerItemsMap.entrySet()) {
            String sellerId = entry.getKey();
            List<CartItem> sellerItems = entry.getValue();
            String sellerName = sellerItems.get(0).getSellerName(); // Assuming all items have same sellerName

            // Prepare seller notification data
            String notificationId = notificationsRef.child(sellerId).push().getKey();
            Map<String, Object> notificationData = new HashMap<>();
            notificationData.put("notificationId", notificationId);
            notificationData.put("title", "New Order Received");
            notificationData.put("message", "You have a new order #" + orderId + " with " + sellerItems.size() + " item(s)!");
            notificationData.put("timestamp", System.currentTimeMillis());
            notificationData.put("isRead", false);
            notificationData.put("type", "new_order");
            notificationData.put("orderId", orderId);

            // Save to Firebase under seller's notifications
            if (notificationId != null) {
                notificationsRef.child(sellerId).child(notificationId)
                        .setValue(notificationData)
                        .addOnSuccessListener(aVoid -> {
                            Log.d("CheckoutActivity", "Seller notification saved for seller: " + sellerId);
                            showSellerNotification(sellerId, orderId, sellerItems.size()); // Show system notification
                        })
                        .addOnFailureListener(e -> {
                            Log.e("CheckoutActivity", "Failed to save seller notification: " + e.getMessage());
                        });
            }
            notificationCounter++;
        }
    }

    // New method to show seller system notification
    private void showSellerNotification(String sellerId, String orderId, int itemCount) {
        Intent intent = new Intent(this, SellerOrdersActivity.class); // Replace with your seller orders activity
        intent.putExtra("orderId", orderId);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        PendingIntent pendingIntent = PendingIntent.getActivity(this, SELLER_NOTIFICATION_ID_BASE + sellerId.hashCode(),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, SELLER_CHANNEL_ID)
                .setSmallIcon(R.drawable.roundlogo)
                .setContentTitle("New Order Received")
                .setContentText("Order #" + orderId + " with " + itemCount + " item(s)")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.notify(SELLER_NOTIFICATION_ID_BASE + sellerId.hashCode(), builder.build());
    }

    private void updateProductQuantities(DatabaseReference productsRef, List<CartItem> cartItems) {
        Log.d("CheckoutActivity", "Updating quantities for " + cartItems.size() + " cart items");

        for (CartItem cartItem : cartItems) {
            String productId = cartItem.getId();
            int purchasedQuantity = cartItem.getQuantity();
            Log.d("CheckoutActivity", "Processing cart item - Product ID: " + productId + ", Quantity: " + purchasedQuantity);

            // Search for the product across all categories
            productsRef.addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    boolean productFound = false;
                    for (DataSnapshot categorySnapshot : snapshot.getChildren()) {
                        DataSnapshot productSnapshot = categorySnapshot.child(productId);
                        if (productSnapshot.exists()) {
                            productFound = true;
                            String category = categorySnapshot.getKey();
                            Log.d("CheckoutActivity", "Found product " + productId + " in category " + category);

                            // Use a transaction to update the quantity atomically
                            DatabaseReference productQuantityRef = productsRef.child(category).child(productId).child("quantity");
                            productQuantityRef.runTransaction(new Transaction.Handler() {
                                @NonNull
                                @Override
                                public Transaction.Result doTransaction(@NonNull MutableData currentData) {
                                    Integer currentQuantity = currentData.getValue(Integer.class);
                                    if (currentQuantity == null) {
                                        Log.w("CheckoutActivity", "Quantity field missing or null for product: " + productId);
                                        return Transaction.success(currentData);
                                    }

                                    int newQuantity = currentQuantity - purchasedQuantity;
                                    if (newQuantity < 0) {
                                        newQuantity = 0;
                                        Log.w("CheckoutActivity", "Product " + productId + " quantity would go below 0, setting to 0");
                                    }
                                    currentData.setValue(newQuantity);
                                    Log.d("CheckoutActivity", "Transaction updating " + productId + " from " + currentQuantity + " to " + newQuantity);
                                    return Transaction.success(currentData);
                                }

                                @Override
                                public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                                    if (error != null) {
                                        Log.e("CheckoutActivity", "Transaction failed for " + productId + ": " + error.getMessage());
                                    } else if (committed) {
                                        Log.d("CheckoutActivity", "Transaction committed for " + productId + ", new quantity: " + snapshot.getValue());
                                    } else {
                                        Log.w("CheckoutActivity", "Transaction not committed for " + productId);
                                    }
                                }
                            });
                            break; // Exit loop once product is found
                        }
                    }
                    if (!productFound) {
                        Log.w("CheckoutActivity", "Product not found in Products node: " + productId);
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e("CheckoutActivity", "Failed to fetch products: " + error.getMessage());
                }
            });
        }


        showLoading(false);
    }

    private void clearCartAfterOrder(String orderId) {
        cartRepository.clearCart(new FirebaseCartRepository.CartOperationCallback() {
            @Override
            public void onComplete(boolean success, String message) {
                if (success) {
                    Log.d("CheckoutActivity", "Cart cleared successfully after order");
                    saveNotificationToFirebase(orderId); // User notification
                    showOrderConfirmationDialog();
                } else {
                    Log.e("CheckoutActivity", "Failed to clear cart: " + message);
                    Toast.makeText(CheckoutActivity.this, "Error: " + message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showOrderConfirmationDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.order_placed)
                .setMessage(R.string.order_confirmation_message)
                .setPositiveButton(R.string.ok, (dialog, which) -> {
                    Intent intent = new Intent(CheckoutActivity.this, ViewMyOrdersActivity.class);
                    startActivity(intent);
                    finish();
                })
                .setCancelable(false)
                .show();
    }

    private void showLoading(boolean isLoading) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Order Notifications";
            String description = "Notifications for order updates";
            int importance = NotificationManager.IMPORTANCE_DEFAULT;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(channel);
        }
    }

    private void saveNotificationToFirebase(String orderId) {
        DatabaseReference notificationsRef = FirebaseDatabase.getInstance("https://simplytek-17b8f-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Notifications")
                .child(USER_ID);

        String notificationId = notificationsRef.push().getKey();
        Map<String, Object> notificationData = new HashMap<>();
        notificationData.put("notificationId", notificationId);
        notificationData.put("title", "Order Placed Successfully");
        notificationData.put("message", "Your order #" + orderId + " has been successfully placed!");
        notificationData.put("timestamp", System.currentTimeMillis());
        notificationData.put("isRead", false);
        notificationData.put("type", "order_confirmation");
        notificationData.put("orderId", orderId);

        if (notificationId != null) {
            notificationsRef.child(notificationId)
                    .setValue(notificationData)
                    .addOnSuccessListener(aVoid -> {
                        Log.d("CheckoutActivity", "Notification saved successfully for order: " + orderId);
                        showOrderNotification(orderId); // Show the notification
                    })
                    .addOnFailureListener(e -> {
                        Log.e("CheckoutActivity", "Failed to save notification: " + e.getMessage());
                        Toast.makeText(this, "Failed to save notification", Toast.LENGTH_SHORT).show();
                    });
        }
    }

    // New method to show the notification
    private void showOrderNotification(String orderId) {
        // Create notification channel (call this once, typically in onCreate)
        createNotificationChannel();

        // Create an intent that will be fired when user taps the notification
        Intent intent = new Intent(this, ViewMyOrdersActivity.class);
        intent.putExtra("orderId", orderId);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Build the notification
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.roundlogo) // Add your notification icon in res/drawable
                .setContentTitle("Order Placed Successfully")
                .setContentText("Your order #" + orderId + " has been successfully placed!")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true); // Removes notification when tapped

        // Show the notification
        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.notify(NOTIFICATION_ID, builder.build());
    }

    // Add seller notification channel
    private void createSellerNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Seller Order Notifications";
            String description = "Notifications for new orders received by sellers";
            int importance = NotificationManager.IMPORTANCE_DEFAULT;
            NotificationChannel channel = new NotificationChannel(SELLER_CHANNEL_ID, name, importance);
            channel.setDescription(description);
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(channel);
        }
    }


}