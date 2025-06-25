<?php


ini_set('display_errors', 0); 
ini_set('display_startup_errors', 0); 
error_reporting(E_ALL); 

header("Content-Type: application/json"); 

include 'db_connect.php'; 

$response = array();


$conn = new mysqli($servername, $username, $password, $dbname);


if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

/**
 * Function to safely unquote and trim a string.
 * This is crucial for handling potential quotes and extra spaces from multipart/form-data.
 *
 * @param string $str The input string.
 * @return string The unquoted and trimmed string.
 */
function unquoteAndTrimString($str) {
    if (is_string($str)) {
        if (strlen($str) >= 2 && $str[0] == '"' && $str[strlen($str) - 1] == '"') {
            $str = substr($str, 1, -1);
        }
        return trim($str);
    }
    return $str;
}


if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    
    $catName = unquoteAndTrimString($_POST['catName'] ?? '');
    $schID = unquoteAndTrimString($_POST['schID'] ?? '');
    $catStatus = "Active"; 

    
    if (empty($catName) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "Category name and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $conn->begin_transaction(); 
    try {
        $sql_last_id = "SELECT catID FROM category ORDER BY catID DESC LIMIT 1 FOR UPDATE";
        $result_last_id = $conn->query($sql_last_id);

        $last_id_num = 0;
        if ($result_last_id === false) {
             throw new Exception("SQL query for last catID failed: " . $conn->error);
        }

        if ($result_last_id->num_rows > 0) {
            $row = $result_last_id->fetch_assoc();
            if (!empty($row['catID'])) {
                $last_id_num = (int) substr($row['catID'], 3); 
            }
        }
        $new_cat_id = "CAT" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
    } catch (Exception $e) {
        $conn->rollback();
        error_log("Error generating catID: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "Failed to generate unique category ID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt = $conn->prepare("INSERT INTO category (catID, catName, catStatus, schID) VALUES (?, ?, ?, ?)");
    if ($stmt === false) {
        $conn->rollback();
        error_log("Failed to prepare statement for category insertion: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare category insertion statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("ssss", $new_cat_id, $catName, $catStatus, $schID);

    try {
        if ($stmt->execute()) {
            $conn->commit();
            $response['status'] = "success";
            $response['message'] = "Post Category added successfully.";
            $response['catID'] = $new_cat_id; 
        } else {
            $conn->rollback();
            error_log("Error executing category insertion: " . $stmt->error);
            $response['status'] = "error";
            $response['message'] = "Failed to add post category: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        $conn->rollback();
        error_log("SQL Exception in add_post_category.php: " . $e->getMessage() . " Code: " . $e->getCode());
        if ($e->getCode() == 1452) { 
            $response['status'] = "error";
            $response['message'] = "Invalid School ID. The provided school does not exist.";
        } elseif ($e->getCode() == 1062) { 
             
            $response['status'] = "error";
            $response['message'] = "A category with this name might already exist.";
        } else {
            $response['status'] = "error";
            $response['message'] = "Database error: " . $e->getMessage();
        }
    } catch (Exception $e) {
        $conn->rollback();
        error_log("General Exception in add_post_category.php: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "An unexpected server error occurred.";
    } finally {
        if ($stmt) {
            $stmt->close();
        }
    }

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>