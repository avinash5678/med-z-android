package com.example.data.repository

import com.example.data.model.LabTest
import com.example.data.model.Medicine

class DiscoveryRepository {

    companion object {
        const val INDIA_PRICE_DISCLAIMER = "Estimated typical range in India — actual prices vary by lab"
        const val INDIA_MED_PRICE_DISCLAIMER = "Estimated typical MRP range in India — varies by brand & pharmacy"
    }

    val sampleMedicines = listOf(
        Medicine(
            id = "med_1",
            name = "Amoxicillin & Clavulanate",
            genericName = "Amoxicillin / Clavulanic Acid",
            category = "Antibiotics",
            form = "Tablet (Strip of 10)",
            strength = "625 mg",
            manufacturer = "Available as generic & Indian brands",
            description = "Broad-spectrum penicillin antibiotic combined with a beta-lactamase inhibitor to treat bacterial infections of the respiratory tract, ear, sinus, and skin.",
            uses = listOf("Sinusitis", "Pneumonia", "Urinary Tract Infection", "Dental Abscess"),
            dosageInfo = "Usually 1 tablet twice daily with meals for 5 to 7 days, as prescribed.",
            sideEffects = listOf("Mild diarrhea", "Nausea", "Skin rash", "Abdominal discomfort"),
            warnings = "Complete full prescribed course. Inform your doctor if allergic to penicillin.",
            prescriptionRequired = true,
            priceEstimate = "₹140 – ₹230"
        ),
        Medicine(
            id = "med_2",
            name = "Metformin HCl ER",
            genericName = "Metformin Hydrochloride Extended-Release",
            category = "Diabetes",
            form = "Tablet (Strip of 15)",
            strength = "500 mg",
            manufacturer = "Available as generic & Indian brands",
            description = "First-line oral anti-hyperglycemic biguanide used to manage type 2 diabetes by decreasing hepatic glucose production and improving insulin sensitivity.",
            uses = listOf("Type 2 Diabetes Mellitus", "Insulin Resistance", "PCOS Support"),
            dosageInfo = "500 mg once daily with evening meal, adjusted according to physician advice.",
            sideEffects = listOf("Temporary stomach upset", "Metallic taste", "Vitamin B12 reduction"),
            warnings = "Take with dinner. Stay hydrated. Periodic kidney function (KFT / eGFR) monitoring advised.",
            prescriptionRequired = true,
            priceEstimate = "₹30 – ₹85"
        ),
        Medicine(
            id = "med_3",
            name = "Atorvastatin Calcium",
            genericName = "Atorvastatin",
            category = "Cardiovascular",
            form = "Tablet (Strip of 15)",
            strength = "20 mg",
            manufacturer = "Available as generic & Indian brands",
            description = "HMG-CoA reductase inhibitor (statin) used to lower LDL cholesterol and triglycerides and reduce cardiovascular risk.",
            uses = listOf("High Cholesterol", "Cardiovascular Risk Prevention", "Atherosclerosis"),
            dosageInfo = "One tablet taken once daily, typically at night, as directed by a doctor.",
            sideEffects = listOf("Muscle ache (myalgia)", "Mild liver enzyme elevation", "Headache"),
            warnings = "Promptly inform your doctor of unexplained muscle tenderness or weakness.",
            prescriptionRequired = true,
            priceEstimate = "₹90 – ₹220"
        ),
        Medicine(
            id = "med_4",
            name = "Montelukast & Levocetirizine",
            genericName = "Montelukast Sodium + Levocetirizine HCl",
            category = "Respiratory",
            form = "Tablet (Strip of 10)",
            strength = "10 mg / 5 mg",
            manufacturer = "Available as generic & Indian brands",
            description = "Dual-action leukotriene receptor antagonist and antihistamine providing relief from allergic rhinitis, seasonal sneezing, and bronchial allergy.",
            uses = listOf("Allergic Rhinitis", "Asthma Adjunct", "Seasonal Allergy", "Chronic Urticaria"),
            dosageInfo = "1 tablet daily at night before sleeping, or as advised.",
            sideEffects = listOf("Mild drowsiness", "Dry mouth", "Headache"),
            warnings = "May cause mild sedation. Avoid alcohol while taking.",
            prescriptionRequired = true,
            priceEstimate = "₹95 – ₹210"
        ),
        Medicine(
            id = "med_5",
            name = "Pantoprazole Gastro-Resistant",
            genericName = "Pantoprazole Sodium",
            category = "Gastrointestinal",
            form = "Tablet (Strip of 15)",
            strength = "40 mg",
            manufacturer = "Available as generic & Indian brands",
            description = "Proton pump inhibitor (PPI) that suppresses gastric acid secretion for reflux, gastritis, and stomach protection.",
            uses = listOf("Acid Reflux / GERD", "Gastritis", "Gastric Ulcers", "NSAID Protection"),
            dosageInfo = "1 tablet taken 30 to 60 minutes before breakfast.",
            sideEffects = listOf("Headache", "Flatulence", "Mild nausea"),
            warnings = "Swallow whole without crushing or chewing.",
            prescriptionRequired = false,
            priceEstimate = "₹75 – ₹170"
        ),
        Medicine(
            id = "med_6",
            name = "Cholecalciferol (Vitamin D3)",
            genericName = "Cholecalciferol",
            category = "Vitamins & Supplements",
            form = "Softgel / Sachet (Pack of 4)",
            strength = "60,000 IU",
            manufacturer = "Available as generic & Indian brands",
            description = "High-potency fat-soluble vitamin essential for calcium absorption, bone mineralization, and immune health.",
            uses = listOf("Vitamin D Deficiency", "Bone Health", "Osteoporosis Support"),
            dosageInfo = "1 softgel or sachet once weekly for 6–8 weeks, or as directed by doctor.",
            sideEffects = listOf("Rarely hypercalcemia with prolonged excessive dosing"),
            warnings = "Take with milk or a meal containing healthy fats for better absorption.",
            prescriptionRequired = false,
            priceEstimate = "₹110 – ₹220"
        )
    )

    val sampleLabTests = listOf(
        LabTest(
            id = "test_cbc",
            testName = "Complete Blood Count (CBC)",
            category = "Blood Test",
            description = "Evaluates overall blood health and screens for anemia, infection, and platelet disorders by measuring haemoglobin, RBC, WBC, and platelets.",
            sampleType = "Blood Sample (EDTA)",
            fastingHours = 0,
            turnaroundTime = "6 – 12 hours",
            whyTaken = "Routine health checkup, fatigue, persistent fever, or suspected anemia.",
            normalRange = "Hb: 13.5–17.5 g/dL (M), 12.0–15.5 g/dL (F) | WBC: 4,000–11,000 /µL | Platelets: 1.5–4.5 lakh /µL",
            priceEstimate = "₹250 – ₹550"
        ),
        LabTest(
            id = "test_hba1c",
            testName = "HbA1c (Glycated Haemoglobin)",
            category = "Diabetes",
            description = "Measures average blood glucose control over the preceding 2 to 3 months. Widely used across India for diabetes screening and follow-up.",
            sampleType = "Blood Sample (EDTA)",
            fastingHours = 0,
            turnaroundTime = "8 – 24 hours",
            whyTaken = "Screen for prediabetes or diabetes and monitor long-term sugar control.",
            normalRange = "Normal: < 5.7% | Prediabetes: 5.7% – 6.4% | Diabetes: ≥ 6.5%",
            priceEstimate = "₹350 – ₹750"
        ),
        LabTest(
            id = "test_lipid",
            testName = "Lipid Profile",
            category = "Cardiac",
            description = "Measures Total Cholesterol, LDL, HDL, VLDL, and Triglycerides to assess heart and vascular risk.",
            sampleType = "Fasting Blood Sample",
            fastingHours = 10,
            turnaroundTime = "12 – 24 hours",
            whyTaken = "Preventive heart screening, blood pressure checkup, or cholesterol monitoring.",
            normalRange = "Total < 200 mg/dL | LDL < 100 mg/dL | HDL > 40 mg/dL (M) / > 50 mg/dL (F) | TG < 150 mg/dL",
            priceEstimate = "₹500 – ₹1,100"
        ),
        LabTest(
            id = "test_lft",
            testName = "Liver Function Test (LFT)",
            category = "Biochemistry",
            description = "Checks SGOT (AST), SGPT (ALT), Bilirubin, Alkaline Phosphatase, and Total Protein / Albumin to evaluate liver health.",
            sampleType = "Blood Sample",
            fastingHours = 8,
            turnaroundTime = "12 – 24 hours",
            whyTaken = "Medication monitoring, jaundice evaluation, fatigue, or routine preventive panel.",
            normalRange = "SGPT/ALT: 7–56 U/L | SGOT/AST: 10–40 U/L | Total Bilirubin: 0.2–1.2 mg/dL",
            priceEstimate = "₹500 – ₹1,200"
        ),
        LabTest(
            id = "test_kft",
            testName = "Kidney Function Test (KFT / RFT)",
            category = "Biochemistry",
            description = "Measures Serum Creatinine, Blood Urea, Uric Acid, Electrolytes (optional), and eGFR to assess kidney filtration.",
            sampleType = "Blood Sample",
            fastingHours = 0,
            turnaroundTime = "8 – 24 hours",
            whyTaken = "Diabetes or hypertension follow-up, swelling, dehydration, or routine checkup.",
            normalRange = "Creatinine: 0.7–1.3 mg/dL | Urea: 15–40 mg/dL | eGFR: > 90 mL/min",
            priceEstimate = "₹500 – ₹1,200"
        ),
        LabTest(
            id = "test_thyroid",
            testName = "Thyroid Profile (T3, T4, TSH)",
            category = "Hormones",
            description = "Evaluates thyroid gland function to screen for hypothyroidism (underactive) or hyperthyroidism (overactive).",
            sampleType = "Blood Sample",
            fastingHours = 0,
            turnaroundTime = "12 – 24 hours",
            whyTaken = "Unexplained weight change, hair fall, fatigue, irregular cycles, or palpitations.",
            normalRange = "TSH: 0.4–4.0 mIU/L | Total T3: 0.8–2.0 ng/mL | Total T4: 5.0–12.0 µg/dL",
            priceEstimate = "₹400 – ₹950"
        ),
        LabTest(
            id = "test_vit_d",
            testName = "Vitamin D (25-OH)",
            category = "Vitamins",
            description = "Checks circulating 25-hydroxy vitamin D levels, commonly screened in India for bone strength, fatigue, and immunity.",
            sampleType = "Blood Sample",
            fastingHours = 0,
            turnaroundTime = "24 – 36 hours",
            whyTaken = "Body aches, low sunlight exposure, fatigue, or bone density evaluation.",
            normalRange = "Deficient: < 20 ng/mL | Insufficient: 20–29 ng/mL | Sufficient: 30–100 ng/mL",
            priceEstimate = "₹700 – ₹1,600"
        ),
        LabTest(
            id = "test_vit_b12",
            testName = "Vitamin B12",
            category = "Vitamins",
            description = "Measures Vitamin B12 level to check for nutritional deficiency affecting nerves, memory, and red blood cell formation.",
            sampleType = "Blood Sample",
            fastingHours = 8,
            turnaroundTime = "24 – 36 hours",
            whyTaken = "Tingling in hands/feet, fatigue, vegetarian/vegan diet, or long-term metformin/PPI use.",
            normalRange = "Typical reference: 200–900 pg/mL (lab methods vary)",
            priceEstimate = "₹600 – ₹1,400"
        )
    )
}
