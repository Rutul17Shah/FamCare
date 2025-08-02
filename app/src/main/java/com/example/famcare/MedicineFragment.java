package com.example.famcare;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;

public class MedicineFragment extends Fragment {

    private static final int SCAN_REQUEST_CODE = 100;

    private ProgressBar progressBar;
    private ListView medicineList;
    private EditText nameInput, doseInput, reasonInput;
    private Button addButton, editButton, deleteButton;
    private ImageButton scanButton;

    private MedicineAdapter adapter;
    private ArrayList<Medicine> medicines = new ArrayList<>();
    private int selectedIndex = -1;

    private FirebaseFirestore db;
    private String userId;
    private ListenerRegistration medicineListener;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.activity_medicine_fragment, container, false);

        progressBar = v.findViewById(R.id.progressBar);
        medicineList = v.findViewById(R.id.medicineList);
        nameInput = v.findViewById(R.id.nameInput);
        doseInput = v.findViewById(R.id.doseInput);
        reasonInput = v.findViewById(R.id.reasonInput);
        addButton = v.findViewById(R.id.addButton);
        editButton = v.findViewById(R.id.editButton);
        deleteButton = v.findViewById(R.id.deleteButton);
        scanButton = v.findViewById(R.id.scanButton);

        db = FirebaseFirestore.getInstance();
        userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        adapter = new MedicineAdapter(getContext(), medicines);
        medicineList.setAdapter(adapter);

        setupClickListeners();
        startMedicineListener();

        return v;
    }

    private void setupClickListeners() {
        medicineList.setOnItemClickListener((parent, view1, pos, id) -> {
            selectedIndex = pos;
            Medicine m = medicines.get(pos);
            nameInput.setText(m.name);
            doseInput.setText(m.dose);
            reasonInput.setText(m.reason);
        });

        addButton.setOnClickListener(v1 -> addMedicine());
        editButton.setOnClickListener(v1 -> editMedicine());
        deleteButton.setOnClickListener(v1 -> confirmDelete());

        scanButton.setOnClickListener(v1 -> {
            Intent scanIntent = new Intent(getActivity(), PillScanActivity.class);
            startActivityForResult(scanIntent, SCAN_REQUEST_CODE);
        });
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == SCAN_REQUEST_CODE && resultCode == Activity.RESULT_OK && data != null) {
            String scannedMedicineName = data.getStringExtra("scanned_medicine_name");
            if (scannedMedicineName != null && !scannedMedicineName.isEmpty()) {
                // Clear previous selections and fill in the scanned medicine name
                selectedIndex = -1;
                clearInputs();
                nameInput.setText(scannedMedicineName);

                // Show a toast to inform user
                Toast.makeText(getContext(), "Scanned medicine: " + scannedMedicineName + "\nPlease add dose and reason.", Toast.LENGTH_LONG).show();

                // Focus on dose input for user convenience
                doseInput.requestFocus();
            }
        }
    }

    private void startMedicineListener() {
        progressBar.setVisibility(View.VISIBLE);
        medicineListener = db.collection("users").document(userId).collection("medicines")
                .addSnapshotListener((snapshots, error) -> {
                    progressBar.setVisibility(View.GONE);
                    if (error != null) {
                        Toast.makeText(getContext(), "Error loading medicines.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    medicines.clear();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Medicine m = doc.toObject(Medicine.class);
                            medicines.add(m);
                        }
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (medicineListener != null) medicineListener.remove();
    }

    private void addMedicine() {
        String name = nameInput.getText().toString().trim();
        String dose = doseInput.getText().toString().trim();
        String reason = reasonInput.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            Toast.makeText(getContext(), "Enter medicine name!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (TextUtils.isEmpty(dose)) {
            Toast.makeText(getContext(), "Enter dose information!", Toast.LENGTH_SHORT).show();
            return;
        }

        String docId = db.collection("users").document(userId)
                .collection("medicines").document().getId();
        Medicine m = new Medicine(docId, name, dose, reason);

        progressBar.setVisibility(View.VISIBLE);
        db.collection("users").document(userId)
                .collection("medicines").document(docId).set(m)
                .addOnSuccessListener(aVoid -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Medicine added!", Toast.LENGTH_SHORT).show();
                    clearInputs();
                    selectedIndex = -1;
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Failed to add medicine.", Toast.LENGTH_SHORT).show();
                });
    }

    private void editMedicine() {
        if (selectedIndex < 0) {
            Toast.makeText(getContext(), "Select a medicine to edit!", Toast.LENGTH_SHORT).show();
            return;
        }
        Medicine med = medicines.get(selectedIndex);
        String name = nameInput.getText().toString().trim();
        String dose = doseInput.getText().toString().trim();
        String reason = reasonInput.getText().toString().trim();

        progressBar.setVisibility(View.VISIBLE);
        db.collection("users").document(userId)
                .collection("medicines").document(med.id)
                .set(new Medicine(med.id, name, dose, reason))
                .addOnSuccessListener(aVoid -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Medicine updated!", Toast.LENGTH_SHORT).show();
                    clearInputs();
                    selectedIndex = -1;
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Failed to update medicine.", Toast.LENGTH_SHORT).show();
                });
    }

    private void confirmDelete() {
        if (selectedIndex < 0) {
            Toast.makeText(getContext(), "Select a medicine to delete!", Toast.LENGTH_SHORT).show();
            return;
        }
        new android.app.AlertDialog.Builder(getContext())
                .setTitle("Delete medicine?")
                .setMessage("Are you sure?")
                .setPositiveButton("Yes", (dialog, which) -> deleteMedicine())
                .setNegativeButton("No", null)
                .show();
    }

    private void deleteMedicine() {
        Medicine med = medicines.get(selectedIndex);
        progressBar.setVisibility(View.VISIBLE);
        db.collection("users").document(userId)
                .collection("medicines").document(med.id)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Medicine deleted!", Toast.LENGTH_SHORT).show();
                    clearInputs();
                    selectedIndex = -1;
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(getContext(), "Failed to delete medicine.", Toast.LENGTH_SHORT).show();
                });
    }

    private void clearInputs() {
        nameInput.setText("");
        doseInput.setText("");
        reasonInput.setText("");
    }
}