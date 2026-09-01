package com.example

import com.example.data.AcademicDetectionConfig
import com.example.util.AcademicDeadlineDetector
import com.example.util.AcademicDetectionResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun testSanitizationStripsPersonalData() {
    val raw = "Hi Aman, Rahul here (+91 9876543210, rahul@college.edu). Please submit DBMS Assignment 2 by 28 August."
    val (sanitized, stripped) = AcademicDeadlineDetector.sanitizeAndFilterPersonalData(raw)
    
    // Assert phone number is stripped
    assertFalse(sanitized.contains("9876543210"))
    assertFalse(sanitized.contains("rahul@college.edu"))
    assertTrue(stripped.any { it.contains("Phone", ignoreCase = true) })
    assertTrue(stripped.any { it.contains("Email", ignoreCase = true) })
    assertTrue(sanitized.contains("DBMS Assignment 2"))
  }

  @Test
  fun testAcademicMetadataExtraction() {
    val text = "DBMS Assignment 2 submit by 28 August."
    val task = AcademicDeadlineDetector.extractDeterministically(
      sanitizedText = text,
      sourceGroup = "FY B.Sc. CS",
      userId = "test_user"
    )

    assertNotNull(task)
    assertEquals("DBMS", task?.subject)
    assertEquals("Assignment 2", task?.task)
    assertEquals("Assignment", task?.type)
    assertTrue(task?.dueDate?.contains("08-28") == true)
  }

  @Test
  fun testPermissionDisabledRejectsProcessing() = runBlocking {
    val config = AcademicDetectionConfig(
      isPermissionGranted = false,
      isDetectionEnabled = false
    )
    val result = AcademicDeadlineDetector.processContent(
      rawContent = "DBMS Assignment 2 submit by 28 August",
      config = config
    )

    assertTrue(result is AcademicDetectionResult.PermissionRevokedOrDisabled)
  }

  @Test
  fun testNonAcademicContentRejected() = runBlocking {
    val config = AcademicDetectionConfig(
      isPermissionGranted = true,
      isDetectionEnabled = true
    )
    val result = AcademicDeadlineDetector.processContent(
      rawContent = "Hey let's go grab some pizza after 5 PM today!",
      config = config
    )

    assertTrue(result is AcademicDetectionResult.NoAcademicContent)
  }
}

