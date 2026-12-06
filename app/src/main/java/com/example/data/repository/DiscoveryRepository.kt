package com.example.data.repository

import com.example.data.model.LabTest
import com.example.data.model.Medicine

class DiscoveryRepository {

    val sampleMedicines = listOf(
        Medicine(
            id = "med_1",
            name = "Amoxicillin & Clavulanate",
            genericName = "Amoxicillin / Clavulanic Acid",
            category = "Antibiotics",
            form = "Tablet",
            strength = "625 mg",
            manufacturer = "GlaxoSmithKline",
            description = "Broad-spectrum penicillin antibiotic combined with a beta-lactamase inhibitor to treat bacterial infections of the respiratory tract, ear, sinus, and skin.",
            uses = listOf("Sinusitis", "Pneumonia", "Urinary Tract Infection", "Dental Abscess"),
            dosageInfo = "Usually 1 tablet twice daily with meals for 5 to 7 days.",
            sideEffects = listOf("Mild diarrhea", "Nausea", "Skin rash", "Abdominal discomfort"),
            warnings = "Complete full prescribed course. Inform physician if allergic to penicillin.",
            prescriptionRequired = true,
            priceEstimate = "$15 - $25"
        ),
        Medicine(
            id = "med_2",
            name = "Metformin HCl ER",
            genericName = "Metformin Hydrochloride Extended-Release",
            category = "Diabetes",
            form = "Tablet",
            strength = "500 mg",
            manufacturer = "Merck / Bristol Myers Squibb",
            description = "First-line oral anti-hyperglycemic biguanide used to manage type 2 diabetes by decreasing hepatic glucose production and improving insulin sensitivity.",
            uses = listOf("Type 2 Diabetes Mellitus", "Insulin Resistance", "PCOS Support"),
            dosageInfo = "500mg once daily with evening meal, titrated according to physician advice.",
            sideEffects = listOf("Temporary stomach upset", "Metallic taste", "Vitamin B12 reduction"),
            warnings = "Take with dinner. Stay hydrated. Regular kidney function (eGFR) monitoring required.",
            prescriptionRequired = true,
            priceEstimate = "$8 - $16"
        ),
        Medicine(
            id = "med_3",
            name = "Atorvastatin Calcium",
            genericName = "Atorvastatin",
            category = "Cardiovascular",
            form = "Tablet",
            strength = "20 mg",
            manufacturer = "Pfizer",
            description = "HMG-CoA reductase inhibitor (statin) used to lower LDL cholesterol, triglycerides and reduce risks of stroke and myocardial infarction.",
            uses = listOf("Hypercholesterolemia", "Cardiovascular Risk Prevention", "Atherosclerosis"),
            dosageInfo = "One tablet taken at bedtime once daily.",
            sideEffects = listOf("Muscle ache (myalgia)", "Mild liver enzyme elevation", "Headache"),
            warnings = "Avoid grapefruit juice. Promptly notify doctor of unexplained muscle tenderness.",
            prescriptionRequired = true,
            priceEstimate = "$12 - $22"
        ),
        Medicine(
            id = "med_4",
            name = "Montelukast & Levocetirizine",
            genericName = "Montelukast Sodium + Levocetirizine HCl",
            category = "Respiratory",
            form = "Tablet",
            strength = "10 mg / 5 mg",
            manufacturer = "Cipla",
            description = "Dual-action leukotriene receptor antagonist and antihistamine providing relief from allergic rhinitis, seasonal sneezing, and bronchial allergy.",
            uses = listOf("Allergic Rhinitis", "Asthma Adjunct", "Seasonal Hay Fever", "Chronic Urticaria"),
            dosageInfo = "1 tablet daily at night before sleeping.",
            sideEffects = listOf("Mild drowsiness", "Dry mouth", "Headache"),
            warnings = "May cause mild sedation. Avoid alcohol while taking.",
            prescriptionRequired = true,
            priceEstimate = "$10 - $18"
        ),
        Medicine(
            id = "med_5",
            name = "Pantoprazole Gastro-Resistant",
            genericName = "Pantoprazole Sodium",
            category = "Gastrointestinal",
            form = "Tablet",
            strength = "40 mg",
            manufacturer = "Takeda",
            description = "Proton pump inhibitor (PPI) that suppresses gastric acid secretion by inhibiting the H+/K+-ATPase pump in gastric parietal cells.",
            uses = listOf("GERD", "Gastric Ulcers", "Acid Reflux", "NSAID Gastric Protection"),
            dosageInfo = "1 tablet taken 30 to 60 minutes before breakfast.",
            sideEffects = listOf("Headache", "Flatulence", "Mild nausea"),
            warnings = "Swallow whole without crushing or chewing.",
            prescriptionRequired = false,
            priceEstimate = "$9 - $17"
        ),
        Medicine(
            id = "med_6",
            name = "Cholecalciferol (Vitamin D3)",
            genericName = "Cholecalciferol",
            category = "Vitamins & Supplements",
            form = "Capsule",
            strength = "60,000 IU",
            manufacturer = "Abbott",
            description = "High-potency fat-soluble vitamin essential for calcium absorption, bone mineralization, and immune system resilience.",
            uses = listOf("Vitamin D Deficiency", "Osteoporosis Prevention", "Immune Defense"),
            dosageInfo = "1 softgel once weekly for 8 weeks, or as directed by doctor.",
            sideEffects = listOf("Rarely hypercalcemia with long-term overdosing"),
            warnings = "Take with a fat-containing meal for optimal absorption.",
            prescriptionRequired = false,
            priceEstimate = "$6 - $12"
        )
    )

    val sampleLabTests = listOf(
        LabTest(
            id = "test_1",
            testName = "Complete Blood Count (CBC) with ESR",
            category = "Blood Test",
            description = "Evaluates overall health and detects a wide range of disorders including anemia, infection, and leukemia. Checks red cells, white cells, hemoglobin, hematocrit, and platelets.",
            sampleType = "Blood Sample (EDTA)",
            fastingHours = 0,
            turnaroundTime = "6 - 12 hours",
            whyTaken = "Routine physical, unexplained fatigue, persistent fever, or suspected anemia.",
            normalRange = "Hb: 13.5-17.5 g/dL (M), 12.0-15.5 g/dL (F) | WBC: 4,500-11,000 /mcL",
            priceEstimate = "$20 - $35"
        ),
        LabTest(
            id = "test_2",
            testName = "Comprehensive Lipid Profile",
            category = "Cardiac",
            description = "Measures cholesterol and triglyceride levels to calculate risk of developing cardiovascular disease, coronary heart disease, and peripheral arterial disease.",
            sampleType = "Fasting Blood Sample",
            fastingHours = 10,
            turnaroundTime = "12 - 24 hours",
            whyTaken = "Screening for heart health, hypertension assessment, or monitoring statin therapy.",
            normalRange = "Total Cholesterol < 200 mg/dL | LDL < 100 mg/dL | HDL > 50 mg/dL | Triglycerides < 150 mg/dL",
            priceEstimate = "$30 - $55"
        ),
        LabTest(
            id = "test_3",
            testName = "HbA1c (Glycated Hemoglobin)",
            category = "Diabetes",
            description = "Reflects the average blood glucose levels over the preceding 2 to 3 months. Essential gold standard for diabetes screening and monitoring.",
            sampleType = "Blood Sample",
            fastingHours = 0,
            turnaroundTime = "8 - 12 hours",
            whyTaken = "Diagnose prediabetes and diabetes; monitor glycemic management.",
            normalRange = "Normal: < 5.7% | Prediabetes: 5.7% - 6.4% | Diabetes: >= 6.5%",
            priceEstimate = "$25 - $40"
        ),
        LabTest(
            id = "test_4",
            testName = "Thyroid Function Test (TSH, Free T3, Free T4)",
            category = "Hormones",
            description = "Assesses thyroid gland activity and screens for hypothyroidism (underactive) or hyperthyroidism (overactive).",
            sampleType = "Blood Sample",
            fastingHours = 0,
            turnaroundTime = "12 - 24 hours",
            whyTaken = "Unexplained weight changes, cold/heat intolerance, fatigue, or palpitations.",
            normalRange = "TSH: 0.4 - 4.0 mIU/L | Free T4: 0.8 - 1.8 ng/dL",
            priceEstimate = "$35 - $60"
        ),
        LabTest(
            id = "test_5",
            testName = "Liver Function Panel (LFT)",
            category = "Biochemistry",
            description = "Tests for ALT, AST, Bilirubin, Alkaline Phosphatase, and Albumin to evaluate hepatic clearance and detect liver inflammation.",
            sampleType = "Fasting Blood Sample",
            fastingHours = 8,
            turnaroundTime = "12 - 24 hours",
            whyTaken = "Routine medication safety, jaundice, alcohol history, abdominal pain.",
            normalRange = "ALT: 7 - 56 U/L | AST: 10 - 40 U/L | Bilirubin: 0.2 - 1.2 mg/dL",
            priceEstimate = "$30 - $50"
        ),
        LabTest(
            id = "test_6",
            testName = "Renal / Kidney Function Test (KFT)",
            category = "Biochemistry",
            description = "Measures Serum Creatinine, Blood Urea Nitrogen (BUN), Uric Acid, and estimated Glomerular Filtration Rate (eGFR) to check kidney health.",
            sampleType = "Blood Sample",
            fastingHours = 4,
            turnaroundTime = "8 - 16 hours",
            whyTaken = "High blood pressure, diabetes checkup, swelling in extremities, dehydration.",
            normalRange = "Creatinine: 0.7 - 1.3 mg/dL | BUN: 7 - 20 mg/dL | eGFR: > 90 mL/min",
            priceEstimate = "$28 - $48"
        )
    )
}
