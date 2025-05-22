<?php
// madmin_login.php

// 1. REMOVE TEMPORARY PHP ERROR DISPLAY SETTINGS.
// These should NOT be present in production code as they can add
// non-JSON output and expose server details.
// error_reporting(E_ALL);
// ini_set('display_errors', 1);

// Include your database connection file.
// Ensure db_connect.php does NOT output any messages itself.
include 'db_connect.php';

$response = array(); // Initialize response array to build the JSON response.

// Check if the request method is POST. This API should only accept POST requests.
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get raw POST data, which is typically JSON from Android clients.
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); // Decode JSON into an associative array.

    // Safely retrieve email and password from the decoded JSON.
    // Use the null coalescing operator (??) to prevent errors if keys are missing.
    $email = $data['email'] ?? '';
    $password = $data['password'] ?? '';

    // Basic server-side validation for empty inputs.
    if (empty($email) || empty($password)) {
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        // Use prepared statements to prevent SQL injection.
        // Table name is 'mainadmin'.
        // Email column is 'madminGmail'.
        // Password column is 'madminPassword'.
        $stmt = $conn->prepare("SELECT madminID, madminGmail, madminPassword FROM mainadmin WHERE madminGmail = ?");

        // Check if the prepared statement was successful.
        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Login Query Prep Failed: " . $conn->error); // Log error for server admin.
        } else {
            // Bind the email parameter to the prepared statement. 's' denotes a string.
            $stmt->bind_param("s", $email);
            // Execute the prepared statement.
            $stmt->execute();
            // Get the result set from the executed statement.
            $result = $stmt->get_result();

            // Check if a user with the given email was found.
            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc(); // Fetch the user's data as an associative array.
                
                // WARNING: Plain-text password comparison.
                // This is INSECURE and NOT RECOMMENDED for production environments.
                // Passwords in your database should be HASHED using password_hash().
                if ($password === $user['madminPassword']) {
                    // Login successful.
                    $response['success'] = true;
                    $response['message'] = "Login successful.";
                    $response['user_id'] = $user['madminID']; // Include user ID in response.
                    $response['email'] = $user['madminGmail']; // Include user email in response.
                    // You can add more user data here if needed (e.g., $user['madminName']).
                } else {
                    // Password mismatch.
                    $response['success'] = false;
                    $response['message'] = "Invalid credentials (password mismatch).";
                }
            } else {
                // Email not found in the database.
                $response['success'] = false;
                $response['message'] = "Invalid credentials (email not found).";
            }
            $stmt->close(); // Close the prepared statement to free up resources.
        }
    }
} else {
    // If the request method is not POST, return an error.
    $response['success'] = false;
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

// Encode the final response array into a JSON string and output it.
// This is the ONLY intended output of this PHP script.
echo json_encode($response);

// Close the database connection.
$conn->close();
?>