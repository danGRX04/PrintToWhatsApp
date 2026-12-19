package com.printtowhatsapp.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 100);
            }
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(64, 64, 64, 64);

        TextView title = new TextView(this);
        title.setText("PrintToWhatsApp");
        title.setTextSize(24f);
        layout.addView(title);

        TextView steps = new TextView(this);
        steps.setText("\n1. Acepta el permiso de notificaciones si aparece.\n\n2. Toca el boton de abajo y activa PrintToWhatsApp en los ajustes de impresion.\n\n3. Abre un correo en Outlook, elige Imprimir y selecciona Enviar a WhatsApp (PDF).");
        steps.setTextSize(16f);
        layout.addView(steps);

        Button btnSettings = new Button(this);
        btnSettings.setText("Abrir ajustes de impresion");
        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_PRINT_SETTINGS);
            startActivity(intent);
        });
        layout.addView(btnSettings);

        setContentView(layout);
    }
}
