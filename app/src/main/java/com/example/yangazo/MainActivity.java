package com.example.yangazo;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.yangazo.models.Conductor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class MainActivity extends AppCompatActivity {

    // UI
    private Spinner spnDistancia;
    private Button btnPedir;

    private TextView txtEstadoA, txtProgresoA, txtConductorA;
    private ProgressBar pgbA;

    private TextView txtEstadoB, txtProgresoB, txtConductorB;
    private ProgressBar pgbB;

    private TextView txtDisponibles;

    // Concurrencia
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    private volatile boolean slotAOcupado = false;
    private volatile boolean slotBOcupado = false;

    // Datos
    private final List<Conductor> conductores = new ArrayList<>(Arrays.asList(
            new Conductor(1, "Andres", true),
            new Conductor(2, "LuisFer", true),
            new Conductor(3, "Tardi", true),
            new Conductor(4, "Shebi", true),
            new Conductor(5, "Guilherme", true)
    ));

    private final Integer[] distancias = new Integer[]{20, 40, 60, 100};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        spnDistancia = findViewById(R.id.spnDistancia);
        btnPedir = findViewById(R.id.btnPedir);

        txtEstadoA = findViewById(R.id.txtEstadoA);
        txtProgresoA = findViewById(R.id.txtProgresoA);
        txtConductorA = findViewById(R.id.txtConductorA);
        pgbA = findViewById(R.id.pgbA);

        txtEstadoB = findViewById(R.id.txtEstadoB);
        txtProgresoB = findViewById(R.id.txtProgresoB);
        txtConductorB = findViewById(R.id.txtConductorB);
        pgbB = findViewById(R.id.pgbB);

        txtDisponibles = findViewById(R.id.txtDisponibles);

        // Spinner
        ArrayAdapter<Integer> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, distancias);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnDistancia.setAdapter(adapter);

        refrescarDisponibles();

        btnPedir.setOnClickListener(v -> {
            Integer d = (Integer) spnDistancia.getSelectedItem();
            if (d == null) d = 5;
            onPedirClick(d);
        });
    }

    private void onPedirClick(int distanciaKm) {
        Conductor c = obtenerConductorDisponible();
        if (c == null) {
            Toast.makeText(this, "Sin conductores disponibles", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!slotAOcupado) {
            slotAOcupado = true;
            c.setDisponible(false);
            setUIInicioSlot('A', c);
            iniciarViajeEnSlot('A', c, distanciaKm);
        } else if (!slotBOcupado) {
            slotBOcupado = true;
            c.setDisponible(false);
            setUIInicioSlot('B', c);
            iniciarViajeEnSlot('B', c, distanciaKm);
        } else {
            Toast.makeText(this, "Máximo 2 viajes simultáneos", Toast.LENGTH_SHORT).show();
            c.setDisponible(true);
        }
        refrescarDisponibles();
    }

    private void setUIInicioSlot(char slot, Conductor c) {
        if (slot == 'A') {
            txtEstadoA.setText("Buscando conductor…");
            txtConductorA.setText("-");
            txtProgresoA.setText("Progreso: 0%");
            pgbA.setProgress(0);
        } else {
            txtEstadoB.setText("Buscando conductor…");
            txtConductorB.setText("-");
            txtProgresoB.setText("Progreso: 0%");
            pgbB.setProgress(0);
        }
    }

    private Conductor obtenerConductorDisponible() {
        for (Conductor c : conductores) {
            if (c.isDisponible()) return c;
        }
        return null;
    }

    private void iniciarViajeEnSlot(char slot, Conductor c, int distanciaKm) {
        // 1) ExecutorService: calcular ETA
        Future<Integer> futureEta = executor.submit(() -> {
            Thread.sleep(150);
            int base = Math.max(5, Math.min(20, distanciaKm + new Random().nextInt(6)));
            return Math.min(25, base);
        });

        // 2) Thread para simular viaje
        new Thread(() -> {
            try {
                int eta = futureEta.get();
                handler.post(() -> {
                    setEstado(slot, "Asignado a " + c.getNombre() + " | ETA: " + eta + " min");
                    setConductor(slot, c.getNombre());
                });
            } catch (Exception ignored) {}

            int pasos = 100;
            int duracionMs = Math.max(1800, distanciaKm * 250);
            int sleep = Math.max(20, duracionMs / pasos);

            for (int p = 0; p <= pasos; p++) {
                final int progreso = p;
                handler.post(() -> actualizarProgreso(slot, progreso));
                try { Thread.sleep(sleep); } catch (InterruptedException ignored) {}
            }

            c.setDisponible(true);
            handler.post(() -> {
                setEstado(slot, "Completado ✅");
                liberarSlot(slot);
                refrescarDisponibles();
            });
        }).start();
    }

    private void actualizarProgreso(char slot, int progreso) {
        if (slot == 'A') {
            pgbA.setProgress(progreso);
            txtProgresoA.setText("Progreso: " + progreso + "%");
        } else {
            pgbB.setProgress(progreso);
            txtProgresoB.setText("Progreso: " + progreso + "%");
        }
    }

    private void setEstado(char slot, String estado) {
        if (slot == 'A') txtEstadoA.setText(estado);
        else txtEstadoB.setText(estado);
    }

    private void setConductor(char slot, String nombre) {
        if (slot == 'A') txtConductorA.setText(nombre);
        else txtConductorB.setText(nombre);
    }

    private void liberarSlot(char slot) {
        if (slot == 'A') slotAOcupado = false;
        else slotBOcupado = false;
    }

    private void refrescarDisponibles() {
        int disponibles = 0;
        for (Conductor c : conductores) if (c.isDisponible()) disponibles++;
        txtDisponibles.setText("Conductores disponibles: " + disponibles);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
