<?php
// admin_login.php

// REMOVE TEMPORARY PHP ERROR DISPLAY SETTINGS for production.
// error_reporting(E_ALL);
// ini_set('display_errors', 1);

// Include your database connection file.
// Ensure db_connect.php does NOT output any messages itself.
include 'db_connect.php';

$response = array(); // Initialize response array to build the JSON response.

// Ensure the response is always JSON
header('Content-Type: application/json');

// Check if the request method is POST.
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get raw POST data, which is typically JSON from Android clients.
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); // Decode JSON into an associative array.

    // Safely retrieve email and password from the decoded JSON.
    $email = $data['email'] ?? '';
    $password = $data['password'] ?? ''; // This is the plain-text password from the client.

    // Basic server-side validation for empty inputs.
    if (empty($email) || empty(trim($password))) {
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        // Use prepared statements to prevent SQL injection.
        // Query the 'admin' table for the user's email and hashed password.
        $stmt = $conn->prepare("SELECT adminID, adminName, adminGmail, adminPassword, schID FROM admin WHERE adminGmail = ?");

        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Admin Login Query Prep Failed: " . $conn->error); // Log error
        } else {
            $stmt->bind_param("s", $email);
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc();
                $hashedPassword = $user['adminPassword']; // Retrieve the hashed password from the database.

                // Use password_verify() to securely compare the submitted plain-text password
                // with the hashed password retrieved from the database.
                if (password_verify($password, $hashedPassword)) {
                    // Login successful.
                    $response['success'] = true;
                    $response['message'] = "Login successful.";
                    // Include relevant admin information in the response
                    $response['admin_info'] = [
                        'admin_id' => $user['adminID'],
                        'email' => $user['adminGmail'],
                        'name' => $user['adminName'],
                        'school_id' => $user['schID'] // Important for admin context
                    ];
                } else {
                    // Password does not match the hash.
                    $response['success'] = false;
                    $response['message'] = "Invalid credentials."; // Generic message for security
                }
            } else {
                // Email not found in the database.
                $response['success'] = false;
                $response['message'] = "Invalid credentials."; // Generic message for security
            }
            $stmt->close();
        }
    }
} else {
    // If the request method is not POST, return an error.
    $response['success'] = false;
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);

// Close the database connection.
$conn->close();
?>