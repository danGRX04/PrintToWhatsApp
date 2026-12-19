package com.printtowhatsapp.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(64, 64, 64, 64);

        TextView title = new TextView(this);
        title.setText("PrintToWhatsApp");
        title.setTextSize(24f);
        layout.addView(title);

        TextView steps = new TextView(this);
        steps.setText("\n1. Toca el boton de abajo y activa PrintToWhatsApp en los ajustes de impresion.\n\n2. Abre un correo en Outlook y elige Imprimir.\n\n3. Selecciona la impresora Enviar a WhatsApp (PDF) y pulsa imprimir.");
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
