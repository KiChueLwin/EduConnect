<?php
// get_parent_students.php - Place this in C:\xampp\htdocs\CommunicationBookAPI\

header('Content-Type: application/json');

ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

include 'db_connect.php';

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed in get_parent_students.php: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $parentId = $_GET['parent_id'] ?? '';
    $schoolId = $_GET['school_id'] ?? ''; // Assuming school ID is also relevant for students

    if (empty($parentId) || empty($schoolId)) {
        $response['status'] = "error";
        $response['message'] = "Parent ID and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $sql = "SELECT stID, stName, clID FROM student WHERE parID = ? AND schID = ? AND stStatus = 'Active'";
    
    if ($stmt = $conn->prepare($sql)) {
        $stmt->bind_param("ss", $parentId, $schoolId);
        $stmt->execute();
        $result = $stmt->get_result();  // test

        $students = array();
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                $students[] = $row;
            }
            $response['status'] = "success";
            $response['message'] = "Students fetched successfully.";
            $response['students'] = $students;
        } else {
            $response['status'] = "success";
            $response['message'] = "No active students found for this parent in this school.";
            $response['students'] = [];
        }
        $stmt->close();
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        $response['students'] = [];
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method.";
}

echo json_encode($response);
$conn->close();
?>