<?php

include 'db_connect.php';

$response = array(); 


header('Content-Type: application/json');

// Check if the request method is POST.
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); 

    // Safely retrieve email and password from the decoded JSON.
    $email = $data['email'] ?? '';
    $password = $data['password'] ?? ''; // This is the plain-text password from the client



    // server-side validation for empty inputs
    if (empty($email) || empty(trim($password))) {
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        
        
        $stmt = $conn->prepare("SELECT adminID, adminName, adminGmail, adminPassword, schID FROM admin WHERE adminGmail = ?");

        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Admin Login Query Prep Failed: " . $conn->error); 
        } else {
            $stmt->bind_param("s", $email);
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc();
                $hashedPassword = $user['adminPassword']; 

                
                if (password_verify($password, $hashedPassword)) {

                    
                    $response['success'] = true;
                    $response['message'] = "Login successful.";


                    
                    $response['admin_info'] = [
                        'admin_id' => $user['adminID'],
                        'email' => $user['adminGmail'],
                        'name' => $user['adminName'],
                        'school_id' => $user['schID'] // Important for admin context
                    ];
                } else {
                    // Password does not match the hash.
                    $response['success'] = false;
                    $response['message'] = "Invalid password."; 
                }
            } else {
                // Email not found in the database.
                $response['success'] = false;
                $response['message'] = "Invalid email."; 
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


$conn->close();
?>