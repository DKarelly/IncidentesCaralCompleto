package com.example.py_damb2026ii;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.py_damb2026ii.databinding.FragmentAdminReportsBinding;
import com.example.py_damb2026ii.repository.DiaCountDto;
import com.example.py_damb2026ii.repository.EstadoCountDto;
import com.example.py_damb2026ii.repository.EstadisticasAdminDto;
import com.example.py_damb2026ii.repository.PrioridadCountDto;
import com.example.py_damb2026ii.repository.RendimientoTecnicosResponseDto;
import com.example.py_damb2026ii.repository.ResultCallback;
import com.example.py_damb2026ii.repository.SucursalDto;
import com.example.py_damb2026ii.repository.SupabaseIncidentRepository;
import com.example.py_damb2026ii.repository.TecnicoRendimientoDto;
import com.example.py_damb2026ii.util.RolHelper;
import com.example.py_damb2026ii.util.SesionHelper;
import com.google.android.material.snackbar.Snackbar;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * AdminReportsFragment
 * Pantalla de reportes, métricas, rendimiento de técnicos y exportación a PDF para administradores.
 */
public class AdminReportsFragment extends Fragment {

    private FragmentAdminReportsBinding binding;
    private SharedPreferences sharedPref;

    private String fechaInicio;
    private String fechaFin;

    private final List<SucursalFiltro> opcionesSucursales = new ArrayList<>();
    private boolean consultandoEstadisticas = false;

    private List<ChartItem> datosPrioridad = new ArrayList<>();
    private List<ChartItem> datosEstado = new ArrayList<>();
    private DonutChartView donutChart;
    private boolean mostrandoPrioridad = true;

    private RendimientoTecnicosResponseDto ultimoRendimientoTecnicos = null;
    private boolean mostrandoTopTecnicos = true;
    private EstadisticasAdminDto ultimoEstadisticasAdmin = null;
    private ActivityResultLauncher<String> pdfExportLauncher;

    public AdminReportsFragment() {}

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pdfExportLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/pdf"),
                uri -> {
                    if (uri != null && ultimoEstadisticasAdmin != null) {
                        generarYGuardarPdf(uri);
                    }
                }
        );
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        sharedPref = requireActivity().getSharedPreferences("USAT_SP", Context.MODE_PRIVATE);
        binding = FragmentAdminReportsBinding.inflate(inflater, container, false);

        boolean puedeExportar = RolHelper.puedeGestionar(requireContext());
        binding.btnExportPdf.setVisibility(puedeExportar ? View.VISIBLE : View.GONE);
        binding.btnExportPdf.setEnabled(puedeExportar);
        binding.btnExportPdf.setClickable(puedeExportar);
        binding.btnExportPdf.setOnClickListener(v -> exportarPdf());

        configurarFechasIniciales();
        configurarGrafico();
        configurarEventos();
        configurarSpinnerInicial();

        cargarSucursales();
        cargarEstadisticas();

        return binding.getRoot();
    }

    private void configurarFechasIniciales() {
        Calendar inicio = Calendar.getInstance();
        inicio.add(Calendar.DAY_OF_MONTH, -30);

        Calendar fin = Calendar.getInstance();

        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        fechaInicio = formato.format(inicio.getTime());
        fechaFin = formato.format(fin.getTime());

        actualizarTextosFechas();
    }

    private void actualizarTextosFechas() {
        if (binding == null) return;
        binding.btnFechaInicio.setText("Desde " + fechaVista(fechaInicio));
        binding.btnFechaFin.setText("Hasta " + fechaVista(fechaFin));
    }

    private String fechaVista(String fecha) {
        if (fecha == null || fecha.length() != 10) return "";
        return fecha.substring(8, 10) + "/" + fecha.substring(5, 7) + "/" + fecha.substring(0, 4);
    }

    private void mostrarSelectorFecha(boolean esInicio) {
        String fechaActual = esInicio ? fechaInicio : fechaFin;
        String[] partes = fechaActual.split("-");

        int anio = Integer.parseInt(partes[0]);
        int mes = Integer.parseInt(partes[1]) - 1;
        int dia = Integer.parseInt(partes[2]);

        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    String seleccionada = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth);

                    if (esInicio) {
                        if (seleccionada.compareTo(fechaFin) > 0) {
                            mostrarMensaje("La fecha inicial no puede ser posterior a la final");
                            return;
                        }
                        fechaInicio = seleccionada;
                    } else {
                        if (seleccionada.compareTo(fechaInicio) < 0) {
                            mostrarMensaje("La fecha final no puede ser anterior a la inicial");
                            return;
                        }
                        fechaFin = seleccionada;
                    }
                    actualizarTextosFechas();
                },
                anio, mes, dia
        );
        dialog.show();
    }

    private void configurarEventos() {
        binding.btnFechaInicio.setOnClickListener(v -> mostrarSelectorFecha(true));
        binding.btnFechaFin.setOnClickListener(v -> mostrarSelectorFecha(false));
        binding.btnAplicarFiltros.setOnClickListener(v -> cargarEstadisticas());

        binding.btnReportePrioridad.setOnClickListener(v -> {
            mostrandoPrioridad = true;
            actualizarGraficoSeleccionado();
        });

        binding.btnReporteEstado.setOnClickListener(v -> {
            mostrandoPrioridad = false;
            actualizarGraficoSeleccionado();
        });

        binding.btnTecnicosTop.setOnClickListener(v -> {
            mostrandoTopTecnicos = true;
            renderizarRendimientoTecnicos();
        });

        binding.btnTecnicosMenor.setOnClickListener(v -> {
            mostrandoTopTecnicos = false;
            renderizarRendimientoTecnicos();
        });
    }

    private void configurarSpinnerInicial() {
        opcionesSucursales.clear();
        opcionesSucursales.add(new SucursalFiltro(null, "Todas las sucursales"));

        ArrayAdapter<SucursalFiltro> adapter = new ArrayAdapter<>(
                requireContext(), android.R.layout.simple_spinner_item, opcionesSucursales
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerSucursalReportes.setAdapter(adapter);
    }

    private void cargarSucursales() {
        SupabaseIncidentRepository.INSTANCE.listarSucursales(
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<List<SucursalDto>>() {
                    @Override
                    public void onSuccess(@NonNull List<SucursalDto> data) {
                        if (!isAdded() || binding == null) return;

                        opcionesSucursales.clear();
                        opcionesSucursales.add(new SucursalFiltro(null, "Todas las sucursales"));

                        for (SucursalDto sucursal : data) {
                            if (sucursal != null) {
                                opcionesSucursales.add(new SucursalFiltro(sucursal.getId(), sucursal.getNombre()));
                            }
                        }

                        ArrayAdapter<SucursalFiltro> adapter = new ArrayAdapter<>(
                                requireContext(), android.R.layout.simple_spinner_item, opcionesSucursales
                        );
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                        binding.spinnerSucursalReportes.setAdapter(adapter);
                        binding.spinnerSucursalReportes.setSelection(0);
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        mostrarMensaje("No se pudieron cargar las sucursales: " + message);
                    }
                }
        );
    }

    private void cargarEstadisticas() {
        cargarEstadisticas(false);
    }

    private void cargarEstadisticas(boolean silencioso) {
        if (binding == null || consultandoEstadisticas) return;

        String token = sharedPref.getString("TOKEN_JWT", "");
        if (token.isEmpty()) {
            if (!silencioso) mostrarMensaje("La sesión no está disponible");
            return;
        }

        String idSucursalStr = null;
        Object seleccion = binding.spinnerSucursalReportes.getSelectedItem();
        if (seleccion instanceof SucursalFiltro) {
            idSucursalStr = ((SucursalFiltro) seleccion).id;
        }

        consultandoEstadisticas = true;
        if (!silencioso) {
            binding.btnAplicarFiltros.setEnabled(false);
            binding.txtEstadoReportes.setVisibility(View.VISIBLE);
            binding.txtEstadoReportes.setText("Consultando estadísticas...");
        }

        SupabaseIncidentRepository.INSTANCE.obtenerEstadisticasAdmin(
                fechaInicio,
                fechaFin,
                idSucursalStr,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<EstadisticasAdminDto>() {
                    @Override
                    public void onSuccess(@NonNull EstadisticasAdminDto data) {
                        consultandoEstadisticas = false;
                        if (!isAdded() || binding == null) return;
                        if (!silencioso) binding.btnAplicarFiltros.setEnabled(true);

                        ultimoEstadisticasAdmin = data;
                        actualizarMetricas(data);
                        convertirDatosGraficos(data);
                        renderizarBarrasSemana(data);
                        actualizarGraficoSeleccionado();

                        binding.txtEstadoReportes.setVisibility(View.GONE);
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        consultandoEstadisticas = false;
                        if (!isAdded() || binding == null) return;
                        if (!silencioso) binding.btnAplicarFiltros.setEnabled(true);

                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }

                        if (!silencioso) {
                            binding.txtEstadoReportes.setVisibility(View.VISIBLE);
                            binding.txtEstadoReportes.setText(message);
                        }
                    }
                }
        );

        SupabaseIncidentRepository.INSTANCE.obtenerRendimientoTecnicos(
                fechaInicio,
                fechaFin,
                idSucursalStr,
                10,
                androidx.lifecycle.LifecycleOwnerKt.getLifecycleScope(this),
                new ResultCallback<RendimientoTecnicosResponseDto>() {
                    @Override
                    public void onSuccess(@NonNull RendimientoTecnicosResponseDto rendimiento) {
                        if (!isAdded() || binding == null) return;
                        ultimoRendimientoTecnicos = rendimiento;
                        renderizarRendimientoTecnicos();
                    }

                    @Override
                    public void onError(@NonNull String message, boolean authExpired) {
                        if (!isAdded() || binding == null) return;
                        if (authExpired) {
                            SesionHelper.cerrarSesionPorVencimiento(requireContext());
                            return;
                        }
                        ultimoRendimientoTecnicos = null;
                        renderizarRendimientoTecnicos();
                    }
                }
        );
    }

    private void renderizarRendimientoTecnicos() {
        if (binding == null) return;
        binding.layoutRendimientoTecnicos.removeAllViews();
        if (ultimoRendimientoTecnicos == null) {
            TextView vacio = crearTexto("Sin técnicos en este período", 12, R.color.textSecondary);
            binding.layoutRendimientoTecnicos.addView(vacio);
            return;
        }

        List<TecnicoRendimientoDto> lista = mostrandoTopTecnicos ? ultimoRendimientoTecnicos.getTop() : ultimoRendimientoTecnicos.getMenor();
        if (lista == null || lista.isEmpty()) {
            TextView vacio = crearTexto("Sin técnicos en este período", 12, R.color.textSecondary);
            binding.layoutRendimientoTecnicos.addView(vacio);
            return;
        }

        for (TecnicoRendimientoDto tec : lista) {
            LinearLayout fila = new LinearLayout(requireContext());
            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setGravity(Gravity.CENTER_VERTICAL);
            fila.setPadding(0, dp(6), 0, dp(6));

            TextView pos = crearTexto("#" + tec.getPosicion(), 12, R.color.caral_green);
            pos.setTypeface(Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams posParams = new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT);
            fila.addView(pos, posParams);

            LinearLayout datos = new LinearLayout(requireContext());
            datos.setOrientation(LinearLayout.VERTICAL);
            TextView nombre = crearTexto(tec.getNombre(), 13, R.color.textPrimary);
            nombre.setTypeface(Typeface.DEFAULT_BOLD);
            TextView sucursal = crearTexto(tec.getSucursalNombre(), 11, R.color.textSecondary);
            datos.addView(nombre);
            datos.addView(sucursal);

            LinearLayout.LayoutParams datosParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            fila.addView(datos, datosParams);

            String tiempoStr = tec.getTiempoPromedioHoras() != null ? String.format(Locale.US, "%.1fh", tec.getTiempoPromedioHoras()) : "—";
            TextView stats = crearTexto("Res: " + tec.getResueltos() + " | Asig: " + tec.getAsignados() + " | Prom: " + tiempoStr, 11, R.color.textSecondary);
            stats.setGravity(Gravity.END);
            LinearLayout.LayoutParams statsParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fila.addView(stats, statsParams);

            binding.layoutRendimientoTecnicos.addView(fila);
        }
    }

    private interface PdfTask {
        void draw(Canvas canvas, float printableWidth);
    }

    private void exportarPdf() {
        if (ultimoEstadisticasAdmin == null) {
            mostrarMensaje("Espere a que carguen las estadísticas para exportar");
            return;
        }
        String fileName = "Reporte_CARAL_" + fechaInicio + "_" + fechaFin + ".pdf";
        pdfExportLauncher.launch(fileName);
    }

    private void drawHorizontalBarChart(Canvas canvas, Paint paint, float startX, float startY, float width, List<ChartItem> items) {
        if (items == null || items.isEmpty()) return;
        int maxVal = 0;
        for (ChartItem item : items) {
            maxVal = Math.max(maxVal, item.total);
        }
        if (maxVal == 0) maxVal = 1;

        float curY = startY;
        paint.setTextSize(10);
        for (ChartItem item : items) {
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setColor(Color.parseColor("#26342C"));
            int totalP = sumarTotales(items);
            int pct = totalP > 0 ? Math.round(item.total * 100f / totalP) : 0;
            canvas.drawText(item.nombre + ": " + item.total + " (" + pct + "%)", startX, curY + 10, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.parseColor("#EAF3EC"));
            float barStartX = startX + 110;
            float barMaxWidth = width - 150;
            canvas.drawRect(barStartX, curY, barStartX + barMaxWidth, curY + 12, paint);

            float fillWidth = barMaxWidth * item.total / maxVal;
            paint.setColor(item.color != 0 ? item.color : Color.parseColor("#197348"));
            canvas.drawRect(barStartX, curY, barStartX + fillWidth, curY + 12, paint);

            curY += 24;
        }
    }

    private void generarYGuardarPdf(android.net.Uri uri) {
        new Thread(() -> {
            try {
                PdfDocument document = new PdfDocument();
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

                int pageWidth = 595;
                int pageHeight = 842;
                int margin = 40;
                float printableWidth = pageWidth - (margin * 2);

                List<PdfTask> drawTasks = new ArrayList<>();

                // Task 1: Header, Applied Filters & Summary
                drawTasks.add((canvas, width) -> {
                    float y = 40;
                    try {
                        android.graphics.Bitmap logo = android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.logo_molino);
                        if (logo != null) {
                            android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(logo, 48, 48, true);
                            canvas.drawBitmap(scaled, 40, y, paint);
                        }
                    } catch (Exception ignored) {}

                    paint.setColor(Color.parseColor("#197348"));
                    paint.setTextSize(18);
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    canvas.drawText("Molino CARAL S.A.C.", 98, y + 30, paint);

                    paint.setColor(Color.parseColor("#197348"));
                    paint.setStrokeWidth(2f);
                    canvas.drawLine(40, y + 50, 555, y + 50, paint);

                    float curY = y + 75;
                    paint.setColor(Color.parseColor("#26342C"));
                    paint.setTextSize(15);
                    canvas.drawText("Reporte de incidentes y métricas", 40, curY, paint);

                    curY += 22;
                    paint.setTextSize(11);
                    paint.setColor(Color.parseColor("#496052"));
                    canvas.drawText("Filtros aplicados — Rango: " + fechaInicio + " al " + fechaFin, 40, curY, paint);

                    Object seleccion = binding.spinnerSucursalReportes.getSelectedItem();
                    String sucursalNombre = seleccion != null ? seleccion.toString() : "Todas";
                    curY += 16;
                    canvas.drawText("Sucursal seleccionada: " + sucursalNombre, 40, curY, paint);

                    SimpleDateFormat sdf = new SimpleDateFormat("dd MMM. yyyy · h:mm a", new Locale("es", "ES"));
                    curY += 16;
                    canvas.drawText("Fecha y hora de generación: " + sdf.format(new Date()), 40, curY, paint);

                    curY += 28;
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setTextSize(13);
                    paint.setColor(Color.parseColor("#197348"));
                    canvas.drawText("Resumen del período", 40, curY, paint);

                    curY += 18;
                    paint.setTypeface(Typeface.DEFAULT);
                    paint.setTextSize(11);
                    paint.setColor(Color.parseColor("#26342C"));
                    canvas.drawText("• Total incidentes período: " + ultimoEstadisticasAdmin.getTotalIncidentesPeriodo(), 50, curY, paint);
                    curY += 16;
                    canvas.drawText("• Total resueltos: " + ultimoEstadisticasAdmin.getTotalResueltosPeriodo(), 50, curY, paint);
                    curY += 16;
                    double avgH = ultimoEstadisticasAdmin.getTiempoPromedioResolucionHoras() != null ? ultimoEstadisticasAdmin.getTiempoPromedioResolucionHoras() : 0.0;
                    canvas.drawText("• Tiempo promedio de resolución: " + String.format(Locale.US, "%.1f horas", avgH), 50, curY, paint);
                });

                // Task 2: Incidentes por Prioridad (con gráfico de barras)
                drawTasks.add((canvas, width) -> {
                    float curY = 50;
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setTextSize(14);
                    paint.setColor(Color.parseColor("#197348"));
                    canvas.drawText("Incidentes por Prioridad", 40, curY, paint);

                    curY += 25;
                    drawHorizontalBarChart(canvas, paint, 40, curY, width, datosPrioridad);
                });

                // Task 3: Incidentes por Estado (con gráfico de barras)
                drawTasks.add((canvas, width) -> {
                    float curY = 50;
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setTextSize(14);
                    paint.setColor(Color.parseColor("#197348"));
                    canvas.drawText("Incidentes por Estado", 40, curY, paint);

                    curY += 25;
                    drawHorizontalBarChart(canvas, paint, 40, curY, width, datosEstado);
                });

                // Task 4: Rendimiento de Técnicos
                drawTasks.add((canvas, width) -> {
                    float curY = 50;
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setTextSize(14);
                    paint.setColor(Color.parseColor("#197348"));
                    canvas.drawText("Rendimiento de Técnicos", 40, curY, paint);

                    curY += 22;
                    paint.setTypeface(Typeface.DEFAULT);
                    paint.setTextSize(11);
                    paint.setColor(Color.parseColor("#26342C"));
                    if (ultimoRendimientoTecnicos != null) {
                        paint.setTypeface(Typeface.DEFAULT_BOLD);
                        canvas.drawText("--- Top Técnicos ---", 40, curY, paint);
                        paint.setTypeface(Typeface.DEFAULT);
                        curY += 18;
                        for (TecnicoRendimientoDto t : ultimoRendimientoTecnicos.getTop()) {
                            String sucName = t.getSucursalNombre() != null ? t.getSucursalNombre() : "—";
                            String tProm = t.getTiempoPromedioHoras() != null ? String.format(Locale.US, "%.1fh", t.getTiempoPromedioHoras()) : "—";
                            canvas.drawText("#" + t.getPosicion() + " " + t.getNombre() + " (" + sucName + ") — Resueltos: " + t.getResueltos() + " | Asig: " + t.getAsignados() + " | Prom: " + tProm, 50, curY, paint);
                            curY += 16;
                        }
                        curY += 10;
                        paint.setTypeface(Typeface.DEFAULT_BOLD);
                        canvas.drawText("--- Menor Resolución ---", 40, curY, paint);
                        paint.setTypeface(Typeface.DEFAULT);
                        curY += 18;
                        for (TecnicoRendimientoDto t : ultimoRendimientoTecnicos.getMenor()) {
                            String sucName = t.getSucursalNombre() != null ? t.getSucursalNombre() : "—";
                            String tProm = t.getTiempoPromedioHoras() != null ? String.format(Locale.US, "%.1fh", t.getTiempoPromedioHoras()) : "—";
                            canvas.drawText("#" + t.getPosicion() + " " + t.getNombre() + " (" + sucName + ") — Resueltos: " + t.getResueltos() + " | Asig: " + t.getAsignados() + " | Prom: " + tProm, 50, curY, paint);
                            curY += 16;
                        }
                    } else {
                        canvas.drawText("Sin datos de técnicos en este período.", 50, curY, paint);
                    }
                });

                int totalPages = drawTasks.size();
                for (int i = 0; i < totalPages; i++) {
                    PdfDocument.PageInfo pInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, i + 1).create();
                    PdfDocument.Page page = document.startPage(pInfo);
                    Canvas canvas = page.getCanvas();

                    drawTasks.get(i).draw(canvas, printableWidth);

                    // Footer
                    paint.setTypeface(Typeface.DEFAULT);
                    paint.setTextSize(9);
                    paint.setColor(Color.parseColor("#496052"));
                    canvas.drawText("Página " + (i + 1) + " de " + totalPages, pageWidth - margin - 80, pageHeight - 25, paint);
                    canvas.drawText("Molino CARAL S.A.C. — Reporte Gerencial", margin, pageHeight - 25, paint);

                    document.finishPage(page);
                }

                OutputStream fos = requireContext().getContentResolver().openOutputStream(uri);
                if (fos != null) {
                    document.writeTo(fos);
                    fos.close();
                }
                document.close();

                requireActivity().runOnUiThread(() -> {
                    Snackbar snackbar = Snackbar.make(binding.getRoot(), "PDF exportado correctamente con gráficos y filtros", Snackbar.LENGTH_LONG);
                    snackbar.setAction("Abrir", v -> abrirPdf(uri));
                    snackbar.show();
                });
            } catch (Exception e) {
                Log.e("EXPORT_PDF", "Error generando PDF", e);
                requireActivity().runOnUiThread(() -> mostrarMensaje("Error al generar PDF: " + e.getMessage()));
            }
        }).start();
    }

    private void abrirPdf(android.net.Uri uri) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            mostrarMensaje("No hay aplicación para abrir PDF");
        }
    }

    private void actualizarMetricas(EstadisticasAdminDto data) {
        if (data == null) return;
        binding.txtMetricAbiertos.setText(String.valueOf(data.getTotalIncidentesPeriodo()));
        binding.txtMetricResueltos.setText(String.valueOf(data.getTotalResueltosPeriodo()));
        double avg = data.getTiempoPromedioResolucionHoras() != null ? data.getTiempoPromedioResolucionHoras() : 0.0;
        binding.txtMetricSla.setText(String.format(Locale.US, "%.1fh", avg));
        binding.txtTotalResueltosSemana.setText(data.getTotalResueltosPeriodo() + " total");
    }

    private void convertirDatosGraficos(EstadisticasAdminDto data) {
        datosPrioridad = new ArrayList<>();
        datosEstado = new ArrayList<>();

        if (data.getPorPrioridad() != null) {
            for (PrioridadCountDto item : data.getPorPrioridad()) {
                datosPrioridad.add(new ChartItem(item.getPrioridad(), item.getTotal(), colorPrioridad(item.getPrioridad())));
            }
        }

        if (data.getPorEstado() != null) {
            for (EstadoCountDto item : data.getPorEstado()) {
                datosEstado.add(new ChartItem(item.getEstado(), item.getTotal(), colorEstado(item.getEstado())));
            }
        }
    }

    private int colorPrioridad(String prioridad) {
        if ("Alta".equalsIgnoreCase(prioridad)) return Color.parseColor("#D27670");
        if ("Media".equalsIgnoreCase(prioridad)) return Color.parseColor("#EFC16E");
        if ("Baja".equalsIgnoreCase(prioridad)) return Color.parseColor("#579879");
        return Color.parseColor("#91A7B5");
    }

    private int colorEstado(String estado) {
        if ("Abierto".equalsIgnoreCase(estado)) return Color.parseColor("#D27670");
        if ("En proceso".equalsIgnoreCase(estado)) return Color.parseColor("#EFC16E");
        if ("Resuelto".equalsIgnoreCase(estado)) return Color.parseColor("#579879");
        if ("Cerrado".equalsIgnoreCase(estado)) return androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_green);
        return Color.parseColor("#91A7B5");
    }

    private void configurarGrafico() {
        donutChart = new DonutChartView(requireContext());
        FrameLayout.LayoutParams parametros = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        );
        binding.containerDonutChart.addView(donutChart, 0, parametros);
    }

    private void actualizarGraficoSeleccionado() {
        if (binding == null || donutChart == null) return;

        List<ChartItem> datos = mostrandoPrioridad ? datosPrioridad : datosEstado;
        int total = sumarTotales(datos);

        binding.txtDonutTotal.setText(String.valueOf(total));
        donutChart.setItems(datos);
        renderizarLeyenda(datos);
        actualizarEstiloBotonesGrafico();
    }

    private void actualizarEstiloBotonesGrafico() {
        int seleccionado = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_green);
        int normal = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.caral_soft_green);

        binding.btnReportePrioridad.setBackgroundTintList(ColorStateList.valueOf(mostrandoPrioridad ? seleccionado : normal));
        binding.btnReportePrioridad.setTextColor(mostrandoPrioridad ? Color.WHITE : seleccionado);
        binding.btnReporteEstado.setBackgroundTintList(ColorStateList.valueOf(mostrandoPrioridad ? normal : seleccionado));
        binding.btnReporteEstado.setTextColor(mostrandoPrioridad ? seleccionado : Color.WHITE);
    }

    private int sumarTotales(List<ChartItem> datos) {
        int total = 0;
        if (datos == null) return total;
        for (ChartItem item : datos) {
            total += item.total;
        }
        return total;
    }

    private void renderizarLeyenda(List<ChartItem> datos) {
        binding.layoutLeyenda.removeAllViews();
        if (datos == null || datos.isEmpty()) {
            TextView vacio = crearTexto("Sin datos disponibles", 12, R.color.textSecondary);
            binding.layoutLeyenda.addView(vacio);
            return;
        }

        int totalGeneral = sumarTotales(datos);

        for (ChartItem item : datos) {
            LinearLayout fila = new LinearLayout(requireContext());
            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setGravity(Gravity.CENTER_VERTICAL);
            fila.setPadding(0, dp(5), 0, dp(5));

            View punto = new View(requireContext());
            GradientDrawable circulo = new GradientDrawable();
            circulo.setShape(GradientDrawable.OVAL);
            circulo.setColor(item.color);
            punto.setBackground(circulo);

            LinearLayout.LayoutParams puntoParams = new LinearLayout.LayoutParams(dp(9), dp(9));
            puntoParams.setMarginEnd(dp(7));
            fila.addView(punto, puntoParams);

            TextView nombre = crearTexto(item.nombre, 11, R.color.textPrimary);
            LinearLayout.LayoutParams nombreParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            fila.addView(nombre, nombreParams);

            TextView cantidad = crearTexto(String.valueOf(item.total), 11, R.color.textPrimary);
            cantidad.setGravity(Gravity.END);
            LinearLayout.LayoutParams cantidadParams = new LinearLayout.LayoutParams(dp(25), ViewGroup.LayoutParams.WRAP_CONTENT);
            fila.addView(cantidad, cantidadParams);

            int porcentaje = totalGeneral > 0 ? Math.round(item.total * 100f / totalGeneral) : 0;
            TextView porcentajeTexto = crearTexto(porcentaje + "%", 10, R.color.textSecondary);
            porcentajeTexto.setGravity(Gravity.END);
            LinearLayout.LayoutParams porcentajeParams = new LinearLayout.LayoutParams(dp(35), ViewGroup.LayoutParams.WRAP_CONTENT);
            fila.addView(porcentajeTexto, porcentajeParams);

            binding.layoutLeyenda.addView(fila);
        }
    }

    private void renderizarBarrasSemana(EstadisticasAdminDto data) {
        binding.layoutBarrasSemana.removeAllViews();
        List<DiaCountDto> dias = data.getResueltosPorDia();

        if (dias == null || dias.isEmpty()) {
            TextView vacio = crearTexto("No hay datos para mostrar", 12, R.color.textSecondary);
            binding.layoutBarrasSemana.addView(vacio);
            return;
        }

        int maximo = 0;
        for (DiaCountDto dia : dias) {
            maximo = Math.max(maximo, dia.getTotal());
        }

        for (DiaCountDto dia : dias) {
            LinearLayout columna = new LinearLayout(requireContext());
            columna.setOrientation(LinearLayout.VERTICAL);
            columna.setGravity(Gravity.CENTER_HORIZONTAL);

            TextView cantidad = crearTexto(String.valueOf(dia.getTotal()), 10, R.color.caral_green);
            cantidad.setGravity(Gravity.CENTER);
            columna.addView(cantidad, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));

            FrameLayout espacioBarra = new FrameLayout(requireContext());
            columna.addView(espacioBarra, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

            int altura = maximo > 0 ? Math.max(5, Math.round(85f * dia.getTotal() / maximo)) : 5;
            View barra = new View(requireContext());
            GradientDrawable fondoBarra = new GradientDrawable();
            fondoBarra.setColor(dia.getTotal() > 0 ? Color.parseColor("#197348") : Color.parseColor("#C9DED0"));
            fondoBarra.setCornerRadius(dp(9));
            barra.setBackground(fondoBarra);

            FrameLayout.LayoutParams barraParams = new FrameLayout.LayoutParams(dp(25), dp(altura), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            espacioBarra.addView(barra, barraParams);

            TextView nombreDia = crearTexto(dia.getFecha(), 10, R.color.textSecondary);
            nombreDia.setGravity(Gravity.CENTER);
            columna.addView(nombreDia, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));

            binding.layoutBarrasSemana.addView(columna, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
    }

    private TextView crearTexto(String texto, int tamanio, int colorResId) {
        TextView tv = new TextView(requireContext());
        tv.setText(texto);
        tv.setTextSize(tamanio);
        tv.setTextColor(ContextCompat.getColor(requireContext(), colorResId));
        return tv;
    }

    private int dp(float valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void mostrarMensaje(String mensaje) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), mensaje, Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
        donutChart = null;
    }

    private static class SucursalFiltro {
        String id;
        String nombre;

        SucursalFiltro(String id, String nombre) {
            this.id = id;
            this.nombre = nombre;
        }

        @NonNull
        @Override
        public String toString() {
            return nombre;
        }
    }

    private static class ChartItem {
        String nombre;
        int total;
        int color;

        ChartItem(String nombre, int total, int color) {
            this.nombre = nombre;
            this.total = total;
            this.color = color;
        }
    }

    private static class DonutChartView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private List<ChartItem> items = new ArrayList<>();

        DonutChartView(Context context) {
            super(context);
        }

        void setItems(List<ChartItem> items) {
            this.items = items != null ? new ArrayList<>(items) : new ArrayList<>();
            invalidate();
        }

        private int dp(float valor) {
            return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
        }

        @Override
        protected void onDraw(@NonNull Canvas canvas) {
            super.onDraw(canvas);
            if (items.isEmpty()) return;

            int total = 0;
            for (ChartItem item : items) {
                total += item.total;
            }
            if (total == 0) return;

            float width = getWidth();
            float height = getHeight();
            float radio = Math.min(width, height) / 2f - dp(10);
            RectF rect = new RectF(width / 2f - radio, height / 2f - radio, width / 2f + radio, height / 2f + radio);

            float startAngle = -90f;
            for (ChartItem item : items) {
                float sweepAngle = 360f * item.total / total;
                paint.setColor(item.color);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(24));
                canvas.drawArc(rect, startAngle, sweepAngle, false, paint);
                startAngle += sweepAngle;
            }
        }
    }
}
