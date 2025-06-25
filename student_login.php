<?php


ini_set('display_errors', 0); //  to 0 for production, 1 for debugging
ini_set('display_startup_errors', 0); // to 0 for production, 1 for debugging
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
    // Get the raw POST data
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); // Decode JSON to associative array

    
    $email = $data['email'] ?? '';
    $password = $data['password'] ?? '';

    
    if (empty($email) || empty(trim($password))) {
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        


        $stmt = $conn->prepare("SELECT stID, stName, stGmail, stPassword, parID, schID FROM student WHERE stGmail = ?");

        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Student Login Query Prep Failed: " . $conn->error);
        } else {
            $stmt->bind_param("s", $email); 
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc(); 
                $hashedPassword = $user['stPassword']; 

                
                if (password_verify($password, $hashedPassword)) {
                    
                    $response['success'] = true;
                    $response['message'] = "Student login successful.";
                    
                    $response['student_info'] = [
                        'stID' => $user['stID'],
                        'stName' => $user['stName'],
                        'stGmail' => $user['stGmail'],
                        'parID' => $user['parID'], 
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
    
    $response['success'] = false;
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response); 
$conn->close(); 

?>