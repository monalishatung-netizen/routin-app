package com.pbschool.routine.data

import com.pbschool.routine.database.SubjectEntity
import com.pbschool.routine.model.SubjectCategory

/**
 * Comprehensive default subject database tailored for Indian and West Bengal schools
 * (WBBSE, WBCHSE, WBBPE, CBSE, ICSE).
 */
object DefaultSubjectsCatalog {

    fun getInitialSubjects(): List<SubjectEntity> = listOf(
        // Languages
        SubjectEntity(name = "Bengali", code = "BNG", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = true, isDefaultCatalog = true),
        SubjectEntity(name = "English", code = "ENG", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = true, isDefaultCatalog = true),
        SubjectEntity(name = "Hindi", code = "HIN", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Sanskrit", code = "SAN", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Urdu", code = "URD", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Nepali", code = "NEP", category = SubjectCategory.LANGUAGE, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Primary
        SubjectEntity(name = "Amar Boi", code = "AMB", category = SubjectCategory.PRIMARY, isImportantBeforeTiffin = true, isDefaultCatalog = true),
        SubjectEntity(name = "Amar Ganit", code = "AMG", category = SubjectCategory.PRIMARY, isImportantBeforeTiffin = true, isDefaultCatalog = true),
        SubjectEntity(name = "Butterfly English", code = "BFE", category = SubjectCategory.PRIMARY, isImportantBeforeTiffin = true, isDefaultCatalog = true),
        SubjectEntity(name = "Amader Paribesh", code = "APR", category = SubjectCategory.PRIMARY, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Swasthya O Sharirshiksha", code = "SSS", category = SubjectCategory.PRIMARY, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // General School Subjects
        SubjectEntity(name = "Mathematics", code = "MATH", category = SubjectCategory.GENERAL, isImportantBeforeTiffin = true, isDefaultCatalog = true),
        SubjectEntity(name = "Environmental Studies", code = "EVS", category = SubjectCategory.GENERAL, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "General Science", code = "GSCI", category = SubjectCategory.GENERAL, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Social Science", code = "SSCI", category = SubjectCategory.GENERAL, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Work Education", code = "WEDU", category = SubjectCategory.GENERAL, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Moral & Value Education", code = "MVE", category = SubjectCategory.GENERAL, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Science
        SubjectEntity(name = "Physical Science", code = "PSCI", category = SubjectCategory.SCIENCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Life Science", code = "LSCI", category = SubjectCategory.SCIENCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Physics", code = "PHY", category = SubjectCategory.SCIENCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Chemistry", code = "CHEM", category = SubjectCategory.SCIENCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Biology", code = "BIO", category = SubjectCategory.SCIENCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Statistics", code = "STAT", category = SubjectCategory.SCIENCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Arts
        SubjectEntity(name = "History", code = "HIST", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Geography", code = "GEO", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Political Science", code = "POLS", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Philosophy", code = "PHIL", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Sociology", code = "SOC", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Education", code = "EDU", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Economics", code = "ECON", category = SubjectCategory.ARTS, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Commerce
        SubjectEntity(name = "Accountancy", code = "ACCT", category = SubjectCategory.COMMERCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Business Studies", code = "BST", category = SubjectCategory.COMMERCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Costing & Taxation", code = "COST", category = SubjectCategory.COMMERCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Commercial Law & Preliminaries of Auditing", code = "CLPA", category = SubjectCategory.COMMERCE, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Computer
        SubjectEntity(name = "Computer", code = "COMP", category = SubjectCategory.COMPUTER, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Computer Application", code = "COMA", category = SubjectCategory.COMPUTER, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Computer Science", code = "COMS", category = SubjectCategory.COMPUTER, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Physical Education & Sports
        SubjectEntity(name = "Sports", code = "SPRT", category = SubjectCategory.PHYSICAL_EDUCATION, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Physical Education", code = "PED", category = SubjectCategory.PHYSICAL_EDUCATION, isImportantBeforeTiffin = false, isDefaultCatalog = true),

        // Drawing and Art
        SubjectEntity(name = "Drawing", code = "DRAW", category = SubjectCategory.DRAWING_ART, isImportantBeforeTiffin = false, isDefaultCatalog = true),
        SubjectEntity(name = "Art & Craft", code = "ART", category = SubjectCategory.DRAWING_ART, isImportantBeforeTiffin = false, isDefaultCatalog = true)
    )

    fun isImportantBeforeTiffinSubject(subjectName: String): Boolean {
        val norm = subjectName.trim().lowercase()
        return norm.contains("bengali") || norm.contains("english") || norm.contains("math") ||
            norm.contains("amar boi") || norm.contains("amar ganit")
    }

    fun isSportsSubject(subjectName: String): Boolean {
        val norm = subjectName.trim().lowercase()
        return norm.contains("sport") || norm.contains("physical education") || norm.contains("sharirshiksha")
    }

    fun isComputerSubject(subjectName: String): Boolean {
        val norm = subjectName.trim().lowercase()
        return norm.contains("computer")
    }

    fun isDrawingSubject(subjectName: String): Boolean {
        val norm = subjectName.trim().lowercase()
        return norm.contains("drawing") || norm.contains("art")
    }
}
