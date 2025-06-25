<?php


ini_set('display_errors', 0); // Set to 0 for production, 1 for debugging
ini_set('display_startup_errors', 0); // Set to 0 for production, 1 for debugging
error_reporting(E_ALL); 

header("Content-Type: application/json"); 

include 'db_connect.php'; 

$response = array();


$conn = new mysqli($servername, $username, $password, $dbname);

// Check database connection
if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['success'] = false;
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}


if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); 

    // Safely retrieve email and password 
    $email = $data['email'] ?? '';
    $password = $data['password'] ?? ''; 

    
    if (empty($email) || empty(trim($password))) {
        $response['success'] = false;
        $response['message'] = "Email and password are required.";
    } else {
        

        $stmt = $conn->prepare("SELECT trID, trName, trMail, trPassword, schID FROM teacher WHERE trMail = ?");

        if ($stmt === false) {
            $response['success'] = false;
            $response['message'] = "Database query preparation failed: " . $conn->error;
            error_log("Teacher Login Query Prep Failed: " . $conn->error);
        } else {
            $stmt->bind_param("s", $email); 
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $user = $result->fetch_assoc(); // Fetch the teacher's data
                $hashedPassword = $user['trPassword']; 

                
                if (password_verify($password, $hashedPassword)) {

                    // Login successful
                    $response['success'] = true;
                    $response['message'] = "Teacher login successful.";
                    
                    $response['teacher_info'] = [    // Include relevant teacher info 
                        'trID' => $user['trID'],
                        'trName' => $user['trName'],
                        'trMail' => $user['trMail'],
                        'schID' => $user['schID'] 
                    ];
                } else {
                   
                    $response['success'] = false;
                    $response['message'] = "Invalid password"; 
                }
            } else {
                // Email not found 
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