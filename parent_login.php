<?php


ini_set('display_errors', 0); // Set to 0 for production, 1 for debugging
ini_set('display_startup_errors', 0); // Set to 0 for production, 1 for debugging
error_reporting(E_ALL); 

header("Content-Type: application/json"); 

include 'db_connect.php'; 

$response = array();


$conn = new mysqli($servername, $username, $password, $dbname);


if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['success'] = false;
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}


if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    
    $json_data = file_get_contents("php://input");   // Get the raw POST data 
    $data = json_decode($json_data, true);  // Decode JSON to associative array

    
    // retrieve them from json 
    $email = $data['email'] ?? '';
    $password = $data['password'] ?? ''; //  plain-text password from client



    // validation for empty inputs
    if (empty($email) || empty(trim($password))) {
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        

        $stmt = $conn->prepare("SELECT parID, parName, parGmail, parPassword, schID FROM parents WHERE parGmail = ?");

        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Parent Login Query Prep Failed: " . $conn->error);
        } else {
            $stmt->bind_param("s", $email); 
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc(); 
                $hashedPassword = $user['parPassword']; // Retrieve the hashed password 

              
                if (password_verify($password, $hashedPassword)) {

                    
                    $response['success'] = true;
                    $response['message'] = "Parent login successful.";
                    
                    $response['parent_info'] = [          // Include relevant parent info 
                        'parID' => $user['parID'],
                        'parName' => $user['parName'],
                        'parGmail' => $user['parGmail'],
                        'schID' => $user['schID'] 
                    ];
                } else {
                    
                    $response['success'] = false;
                    $response['message'] = "Invalid password";
                }
            } else {
                
                $response['success'] = false;
                $response['message'] = "Invalid email"; 
            }
            $stmt->close(); 
        }
    }
} else {
    
    $response['success'] = false;   // If request method is not POST, return an error
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response); 
$conn->close(); 

?>