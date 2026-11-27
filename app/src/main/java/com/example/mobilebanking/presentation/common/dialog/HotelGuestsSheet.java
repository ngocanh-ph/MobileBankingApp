package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;

import com.example.mobilebanking.databinding.DialogHotelGuestsBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/** Bottom sheet "Số phòng và khách": đếm số phòng và số người lớn bằng nút cộng trừ; số người lớn không ít hơn số phòng. */
public final class HotelGuestsSheet {

    public static final int MAX_ROOMS = 5;
    public static final int MAX_ADULTS = 10;

    public interface OnPicked {
        void onPicked(int rooms, int adults);
    }

    private final DialogHotelGuestsBinding binding;
    private int rooms;
    private int adults;

    private HotelGuestsSheet(@NonNull Context context, int rooms, int adults) {
        this.binding = DialogHotelGuestsBinding.inflate(LayoutInflater.from(context));
        this.rooms = rooms;
        this.adults = adults;
    }

    public static void show(@NonNull Context context, int rooms, int adults, @NonNull OnPicked onPicked) {
        HotelGuestsSheet sheet = new HotelGuestsSheet(context, rooms, adults);
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        dialog.setContentView(sheet.binding.getRoot());
        sheet.binding.btnGuestsClose.setOnClickListener(v -> dialog.dismiss());
        sheet.binding.btnRoomsMinus.setOnClickListener(v -> sheet.setRooms(sheet.rooms - 1));
        sheet.binding.btnRoomsPlus.setOnClickListener(v -> sheet.setRooms(sheet.rooms + 1));
        sheet.binding.btnAdultsMinus.setOnClickListener(v -> sheet.setAdults(sheet.adults - 1));
        sheet.binding.btnAdultsPlus.setOnClickListener(v -> sheet.setAdults(sheet.adults + 1));
        sheet.binding.btnGuestsDone.setOnClickListener(v -> {
            dialog.dismiss();
            onPicked.onPicked(sheet.rooms, sheet.adults);
        });
        sheet.render();
        dialog.show();
    }

    private void setRooms(int value) {
        rooms = Math.max(1, Math.min(MAX_ROOMS, value));
        adults = Math.max(adults, rooms);
        render();
    }

    private void setAdults(int value) {
        adults = Math.max(rooms, Math.min(MAX_ADULTS, value));
        render();
    }

    private void render() {
        binding.tvRoomsValue.setText(String.valueOf(rooms));
        binding.tvAdultsValue.setText(String.valueOf(adults));
        binding.btnRoomsMinus.setAlpha(rooms > 1 ? 1f : 0.3f);
        binding.btnRoomsPlus.setAlpha(rooms < MAX_ROOMS ? 1f : 0.3f);
        binding.btnAdultsMinus.setAlpha(adults > rooms ? 1f : 0.3f);
        binding.btnAdultsPlus.setAlpha(adults < MAX_ADULTS ? 1f : 0.3f);
    }
}
