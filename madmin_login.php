<?php
// madmin_login.php

// REMOVE TEMPORARY PHP ERROR DISPLAY SETTINGS for production.
// error_reporting(E_ALL);
// ini_set('display_errors', 1);

// Include your database connection file.
include 'db_connect.php';

$response = array(); // Initialize response array to build the JSON response.

// Check if the request method is POST.
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true);

    $email = $data['email'] ?? '';
    $password = $data['password'] ?? ''; // This is the plain-text password from the client.

    if (empty($email) || empty(trim($password))) { // Added trim for password too
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        // Prepare statement to fetch the stored HASHED password for the given email.
        // The column 'madminPassword' should now store the hashed password.
        $stmt = $conn->prepare("SELECT madminID, madminGmail, madminPassword FROM mainadmin WHERE madminGmail = ?");

        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Login Query Prep Failed: " . $conn->error);
        } else {
            $stmt->bind_param("s", $email);
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc();
                $hashedPassword = $user['madminPassword']; // Retrieve the hashed password from the database.

                // Use password_verify() to securely compare the submitted plain-text password
                // with the hashed password retrieved from the database.
                if (password_verify($password, $hashedPassword)) {
                    // Login successful.
                    $response['success'] = true;
                    $response['message'] = "Login successful.";
                    $response['user_id'] = $user['madminID'];
                    $response['email'] = $user['madminGmail'];
                } else {
                    // Password does not match the hash.
                    $response['success'] = false;
                    $response['message'] = "Invalid credentials."; // Generic message for security
                }
            } else {
                // Email not found.
                $response['success'] = false;
                $response['message'] = "Invalid credentials."; // Generic message for security
            }
            $stmt->close();
        }
    }
} else {
    $response['success'] = false;
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

header('Content-Type: application/json'); // Ensure the content type is set to JSON
echo json_encode($response);

$conn->close();
?>