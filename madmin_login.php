<?php

include 'db_connect.php';

$response = array(); 


if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true);

    $email = $data['email'] ?? '';
    $password = $data['password'] ?? ''; 

    if (empty($email) || empty(trim($password))) { 
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        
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
                $hashedPassword = $user['madminPassword']; // Retrieve the hashed password

                // compare plain text pwd and hashed pwd
                if (password_verify($password, $hashedPassword)) {

                    // successful
                    $response['success'] = true;
                    $response['message'] = "Login successful.";
                    $response['user_id'] = $user['madminID'];
                    $response['email'] = $user['madminGmail'];
                } else {

                    // Password does not match the hash
                    $response['success'] = false;
                    $response['message'] = "Invalid password"; 
                }
            } else {
                // Email error
                $response['success'] = false;
                $response['message'] = "Invalid email"; 
            }
            $stmt->close();
        }
    }
} else {
    $response['success'] = false;
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

header('Content-Type: application/json'); 
echo json_encode($response);

$conn->close();
?>