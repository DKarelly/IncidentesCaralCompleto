
package com.example.py_damb2026ii;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.py_damb2026ii.Interface.JCPyAnyApi;
import com.example.py_damb2026ii.databinding.FragmentAdminReportsBinding;
import com.example.py_damb2026ii.model.RptaEstadisticasAdministrador;
import com.example.py_damb2026ii.model.RptaObtenerSucursales;
import com.example.py_damb2026ii.network.SucursalEntry;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.example.py_damb2026ii.util.RefrescoPeriodico;

/**
 * AdminReportsFragment
 * Pantalla de reportes, métricas y estadísticas para administradores.
 * Permite filtrar por rango de fechas y sucursales, mostrando indicadores de rendimiento (KPIs),
 * distribución por categoría/prioridad y gráficos métricos.
 */
public class AdminReportsFragment extends Fragment {

    private FragmentAdminReportsBinding binding;

    private SharedPreferences sharedPref;

    private JCPyAnyApi api;

    private String fechaInicio;
    private String fechaFin;

    private final List<SucursalFiltro> opcionesSucursales =
            new ArrayList<>();


    private boolean consultandoEstadisticas = false;

    private final RefrescoPeriodico refrescoReportes =
            new RefrescoPeriodico(
                    30000,
                    () -> cargarEstadisticas(true)
            );


    private List<ChartItem> datosPrioridad = new ArrayList<>();
    private List<ChartItem> datosEstado = new ArrayList<>();

    private DonutChartView donutChart;

    private boolean mostrandoPrioridad = true;


    public AdminReportsFragment() {
        // Constructor obligatorio
    }


    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState) {

        sharedPref = requireActivity().getSharedPreferences(
                "USAT_SP",
                Context.MODE_PRIVATE
        );

        binding = FragmentAdminReportsBinding.inflate(
                inflater,
                container,
                false
        );

        // Configurar Retrofit
        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl(getString(R.string.dominioWS))
                .addConverterFactory(
                        GsonConverterFactory.create()
                )
                .build();

        api = retrofit.create(JCPyAnyApi.class);

        // Configurar pantalla
        configurarFechasIniciales();
        configurarGrafico();
        configurarEventos();
        configurarSpinnerInicial();

        // Consultar información real
        cargarSucursales();
        cargarEstadisticas();

        return binding.getRoot();
    }


    // =====================================================
    // FECHAS
    // =====================================================

    private void configurarFechasIniciales() {

        Calendar inicio = Calendar.getInstance();

        int diferencia = (inicio.get(Calendar.DAY_OF_WEEK) + 5) % 7;

        inicio.add(Calendar.DAY_OF_MONTH, -diferencia);

        Calendar fin = (Calendar) inicio.clone();

        fin.add(Calendar.DAY_OF_MONTH, 6);

        SimpleDateFormat formato =
                new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        fechaInicio = formato.format(inicio.getTime());
        fechaFin = formato.format(fin.getTime());

        actualizarTextosFechas();
    }


    private void actualizarTextosFechas() {

        if (binding == null) return;

        binding.btnFechaInicio.setText(
                "Desde " + fechaVista(fechaInicio)
        );

        binding.btnFechaFin.setText(
                "Hasta " + fechaVista(fechaFin)
        );
    }


    private String fechaVista(String fecha) {

        if (fecha == null || fecha.length() != 10) {
            return "";
        }

        return fecha.substring(8, 10) + "/"
                + fecha.substring(5, 7) + "/"
                + fecha.substring(0, 4);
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

                    String seleccionada = String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            year,
                            month + 1,
                            dayOfMonth
                    );

                    if (esInicio) {

                        if (seleccionada.compareTo(fechaFin) > 0) {
                            mostrarMensaje(
                                    "La fecha inicial no puede ser posterior a la final"
                            );
                            return;
                        }

                        fechaInicio = seleccionada;

                    } else {

                        if (seleccionada.compareTo(fechaInicio) < 0) {
                            mostrarMensaje(
                                    "La fecha final no puede ser anterior a la inicial"
                            );
                            return;
                        }

                        fechaFin = seleccionada;
                    }

                    actualizarTextosFechas();
                },
                anio,
                mes,
                dia
        );

        dialog.show();
    }


    // =====================================================
    // EVENTOS
    // =====================================================

    private void configurarEventos() {

        binding.btnFechaInicio.setOnClickListener(v ->
                mostrarSelectorFecha(true)
        );

        binding.btnFechaFin.setOnClickListener(v ->
                mostrarSelectorFecha(false)
        );

        binding.btnAplicarFiltros.setOnClickListener(v ->
                cargarEstadisticas()
        );

        binding.btnReportePrioridad.setOnClickListener(v -> {
            mostrandoPrioridad = true;
            actualizarGraficoSeleccionado();
        });

        binding.btnReporteEstado.setOnClickListener(v -> {
            mostrandoPrioridad = false;
            actualizarGraficoSeleccionado();
        });
    }


    // =====================================================
    // SUCURSALES
    // =====================================================

    private void configurarSpinnerInicial() {

        opcionesSucursales.clear();

        opcionesSucursales.add(
                new SucursalFiltro(
                        null,
                        "Todas las sucursales"
                )
        );

        ArrayAdapter<SucursalFiltro> adapter =
                new ArrayAdapter<>(
                        requireContext(),
                        android.R.layout.simple_spinner_item,
                        opcionesSucursales
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        binding.spinnerSucursalReportes.setAdapter(adapter);
    }


    private void cargarSucursales() {

        String token = sharedPref.getString(
                "TOKEN_JWT",
                ""
        );

        if (token.isEmpty()) return;

        api.obtenerSucursales("JWT " + token)
                .enqueue(new Callback<RptaObtenerSucursales>() {

                    @Override
                    public void onResponse(
                            @NonNull Call<RptaObtenerSucursales> call,
                            @NonNull Response<RptaObtenerSucursales> response) {

                        if (!isAdded() || binding == null) return;

                        RptaObtenerSucursales resultado = response.body();

                        if (!response.isSuccessful()
                                || resultado == null
                                || resultado.getCode() != 1
                                || resultado.getData() == null) {

                            mostrarMensaje(
                                    "No se pudieron cargar las sucursales"
                            );
                            return;
                        }

                        opcionesSucursales.clear();

                        opcionesSucursales.add(
                                new SucursalFiltro(
                                        null,
                                        "Todas las sucursales"
                                )
                        );

                        for (SucursalEntry sucursal : resultado.getData()) {

                            if (sucursal != null) {

                                opcionesSucursales.add(
                                        new SucursalFiltro(
                                                sucursal.id,
                                                sucursal.nombre
                                        )
                                );
                            }
                        }

                        ArrayAdapter<SucursalFiltro> adapter =
                                new ArrayAdapter<>(
                                        requireContext(),
                                        android.R.layout.simple_spinner_item,
                                        opcionesSucursales
                                );

                        adapter.setDropDownViewResource(
                                android.R.layout.simple_spinner_dropdown_item
                        );

                        binding.spinnerSucursalReportes.setAdapter(adapter);
                        binding.spinnerSucursalReportes.setSelection(0);
                    }


                    @Override
                    public void onFailure(
                            @NonNull Call<RptaObtenerSucursales> call,
                            @NonNull Throwable t) {

                        if (!isAdded() || binding == null) return;

                        mostrarMensaje(
                                "Error al consultar las sucursales"
                        );
                    }
                });
    }


    // =====================================================
    // CONSULTAR ESTADISTICAS
    // =====================================================


    private void cargarEstadisticas() {
        cargarEstadisticas(false);
    }

    private void cargarEstadisticas(boolean silencioso) {

        if (binding == null || api == null) return;

        // Evitar consultas duplicadas
        if (consultandoEstadisticas) return;

        String token = sharedPref.getString(
                "TOKEN_JWT", ""
        );

        if (token.isEmpty()) {
            if (!silencioso) {
                mostrarMensaje("La sesión no está disponible");
            }
            return;
        }

        Integer idSucursal = null;

        Object seleccion =
                binding.spinnerSucursalReportes.getSelectedItem();

        if (seleccion instanceof SucursalFiltro) {
            idSucursal = ((SucursalFiltro) seleccion).id;
        }

        consultandoEstadisticas = true;

        // Solo mostrar carga cuando el usuario aplica filtros
        if (!silencioso) {

            binding.btnAplicarFiltros.setEnabled(false);

            binding.txtEstadoReportes.setVisibility(View.VISIBLE);

            binding.txtEstadoReportes.setText(
                    "Consultando estadísticas..."
            );
        }

        api.obtenerEstadisticasAdministrador(
                "JWT " + token,
                fechaInicio,
                fechaFin,
                idSucursal
        ).enqueue(new Callback<RptaEstadisticasAdministrador>() {

            @Override
            public void onResponse(
                    @NonNull Call<RptaEstadisticasAdministrador> call,
                    @NonNull Response<RptaEstadisticasAdministrador> response) {

                consultandoEstadisticas = false;

                if (!isAdded() || binding == null) return;

                if (!silencioso) {
                    binding.btnAplicarFiltros.setEnabled(true);
                }

                if (response.code() == 401) {

                    com.example.py_damb2026ii.util.SesionHelper
                            .cerrarSesionPorVencimiento(
                                    requireContext()
                            );

                    return;
                }

                RptaEstadisticasAdministrador resultado =
                        response.body();

                if (!response.isSuccessful()
                        || resultado == null
                        || resultado.getCode() != 1
                        || resultado.getData() == null) {

                    if (!silencioso) {

                        binding.txtEstadoReportes.setVisibility(
                                View.VISIBLE
                        );

                        binding.txtEstadoReportes.setText(
                                "No se pudieron cargar las estadísticas. HTTP "
                                        + response.code()
                        );
                    }

                    return;
                }

                // Actualizar los datos reales
                actualizarMetricas(resultado.getData());

                convertirDatosGraficos(resultado.getData());

                renderizarBarrasSemana(resultado.getData());

                actualizarGraficoSeleccionado();

                // Ocultar mensajes anteriores
                binding.txtEstadoReportes.setVisibility(
                        View.GONE
                );
            }

            @Override
            public void onFailure(
                    @NonNull Call<RptaEstadisticasAdministrador> call,
                    @NonNull Throwable t) {

                consultandoEstadisticas = false;

                if (!isAdded() || binding == null) return;

                if (!silencioso) {

                    binding.btnAplicarFiltros.setEnabled(true);

                    binding.txtEstadoReportes.setVisibility(
                            View.VISIBLE
                    );

                    binding.txtEstadoReportes.setText(
                            "No se pudo conectar con el servidor"
                    );
                }

                // En actualización silenciosa se conservan
                // las estadísticas que ya están visibles.
            }
        });
    }



    // =====================================================
    // ACTUALIZAR TARJETAS
    // =====================================================

    private void actualizarMetricas(
            RptaEstadisticasAdministrador.Data data) {

        RptaEstadisticasAdministrador.Metricas metricas =
                data.getMetricas();

        if (metricas == null) return;

        binding.txtMetricAbiertos.setText(
                String.valueOf(metricas.getAbiertos())
        );

        binding.txtMetricResueltos.setText(
                String.valueOf(metricas.getResueltos_hoy())
        );

        binding.txtMetricSla.setText(
                String.valueOf(metricas.getSla_incumplidos())
        );

        binding.txtTotalResueltosSemana.setText(
                data.getTotal_resueltos_periodo() + " total"
        );
    }


    // =====================================================
    // PREPARAR DATOS DE LOS GRAFICOS
    // =====================================================

    private void convertirDatosGraficos(
            RptaEstadisticasAdministrador.Data data) {

        datosPrioridad = new ArrayList<>();
        datosEstado = new ArrayList<>();

        if (data.getPor_prioridad() != null) {

            for (RptaEstadisticasAdministrador.DistribucionPrioridad item
                    : data.getPor_prioridad()) {

                datosPrioridad.add(
                        new ChartItem(
                                item.getPrioridad(),
                                item.getTotal(),
                                colorPrioridad(item.getPrioridad())
                        )
                );
            }
        }

        if (data.getPor_estado() != null) {

            for (RptaEstadisticasAdministrador.DistribucionEstado item
                    : data.getPor_estado()) {

                datosEstado.add(
                        new ChartItem(
                                item.getEstado(),
                                item.getTotal(),
                                colorEstado(item.getEstado())
                        )
                );
            }
        }
    }


    private int colorPrioridad(String prioridad) {

        if ("Alta".equalsIgnoreCase(prioridad)) {
            return Color.parseColor("#D27670");
        }

        if ("Media".equalsIgnoreCase(prioridad)) {
            return Color.parseColor("#EFC16E");
        }

        if ("Baja".equalsIgnoreCase(prioridad)) {
            return Color.parseColor("#579879");
        }

        return Color.parseColor("#91A7B5");
    }


    private int colorEstado(String estado) {

        if ("Abierto".equalsIgnoreCase(estado)) {
            return Color.parseColor("#D27670");
        }

        if ("En proceso".equalsIgnoreCase(estado)) {
            return Color.parseColor("#EFC16E");
        }

        if ("Resuelto".equalsIgnoreCase(estado)) {
            return Color.parseColor("#579879");
        }

        if ("Cerrado".equalsIgnoreCase(estado)) {
            return Color.parseColor("#4E7D9A");
        }

        return Color.parseColor("#91A7B5");
    }


    // =====================================================
    // GRAFICO CIRCULAR
    // =====================================================

    private void configurarGrafico() {

        donutChart = new DonutChartView(requireContext());

        FrameLayout.LayoutParams parametros =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );

        binding.containerDonutChart.addView(
                donutChart,
                0,
                parametros
        );
    }


    private void actualizarGraficoSeleccionado() {

        if (binding == null || donutChart == null) return;

        List<ChartItem> datos = mostrandoPrioridad
                ? datosPrioridad
                : datosEstado;

        int total = sumarTotales(datos);

        binding.txtDonutTotal.setText(
                String.valueOf(total)
        );

        donutChart.setItems(datos);

        renderizarLeyenda(datos);

        actualizarEstiloBotonesGrafico();
    }


    private void actualizarEstiloBotonesGrafico() {

        int seleccionado = Color.parseColor("#4E7D9A");
        int normal = Color.parseColor("#E7F2F8");

        binding.btnReportePrioridad.setBackgroundTintList(
                ColorStateList.valueOf(
                        mostrandoPrioridad ? seleccionado : normal
                )
        );

        binding.btnReportePrioridad.setTextColor(
                mostrandoPrioridad ? Color.WHITE : seleccionado
        );

        binding.btnReporteEstado.setBackgroundTintList(
                ColorStateList.valueOf(
                        mostrandoPrioridad ? normal : seleccionado
                )
        );

        binding.btnReporteEstado.setTextColor(
                mostrandoPrioridad ? seleccionado : Color.WHITE
        );
    }


    private int sumarTotales(List<ChartItem> datos) {

        int total = 0;

        if (datos == null) return total;

        for (ChartItem item : datos) {
            total += item.total;
        }

        return total;
    }


    // =====================================================
    // LEYENDA DEL GRAFICO
    // =====================================================

    private void renderizarLeyenda(List<ChartItem> datos) {

        binding.layoutLeyenda.removeAllViews();

        if (datos == null || datos.isEmpty()) {

            TextView vacio = crearTexto(
                    "Sin datos disponibles",
                    12,
                    "#71869A"
            );

            binding.layoutLeyenda.addView(vacio);

            return;
        }

        int totalGeneral = sumarTotales(datos);

        for (ChartItem item : datos) {

            LinearLayout fila = new LinearLayout(requireContext());

            fila.setOrientation(LinearLayout.HORIZONTAL);
            fila.setGravity(Gravity.CENTER_VERTICAL);

            fila.setPadding(0, dp(5), 0, dp(5));

            // Indicador de color
            View punto = new View(requireContext());

            GradientDrawable circulo = new GradientDrawable();
            circulo.setShape(GradientDrawable.OVAL);
            circulo.setColor(item.color);

            punto.setBackground(circulo);

            LinearLayout.LayoutParams puntoParams =
                    new LinearLayout.LayoutParams(
                            dp(9),
                            dp(9)
                    );

            puntoParams.setMarginEnd(dp(7));

            fila.addView(punto, puntoParams);

            // Nombre
            TextView nombre = crearTexto(
                    item.nombre,
                    11,
                    "#25465C"
            );

            LinearLayout.LayoutParams nombreParams =
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1
                    );

            fila.addView(nombre, nombreParams);

            // Cantidad
            TextView cantidad = crearTexto(
                    String.valueOf(item.total),
                    11,
                    "#25465C"
            );

            cantidad.setGravity(Gravity.END);

            LinearLayout.LayoutParams cantidadParams =
                    new LinearLayout.LayoutParams(
                            dp(25),
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            fila.addView(cantidad, cantidadParams);

            // Porcentaje
            int porcentaje = totalGeneral > 0
                    ? Math.round(item.total * 100f / totalGeneral)
                    : 0;

            TextView porcentajeTexto = crearTexto(
                    porcentaje + "%",
                    10,
                    "#71869A"
            );

            porcentajeTexto.setGravity(Gravity.END);

            LinearLayout.LayoutParams porcentajeParams =
                    new LinearLayout.LayoutParams(
                            dp(35),
                            ViewGroup.LayoutParams.WRAP_CONTENT
                    );

            fila.addView(porcentajeTexto, porcentajeParams);

            binding.layoutLeyenda.addView(fila);
        }
    }


    // =====================================================
    // GRAFICO DE BARRAS SEMANAL
    // =====================================================

    private void renderizarBarrasSemana(
            RptaEstadisticasAdministrador.Data data) {

        binding.layoutBarrasSemana.removeAllViews();

        List<RptaEstadisticasAdministrador.ResueltosPorDia> dias =
                data.getResueltos_por_dia();

        if (dias == null || dias.isEmpty()) {

            TextView vacio = crearTexto(
                    "No hay datos para mostrar",
                    12,
                    "#71869A"
            );

            binding.layoutBarrasSemana.addView(vacio);

            return;
        }

        int maximo = 0;

        for (RptaEstadisticasAdministrador.ResueltosPorDia dia : dias) {

            maximo = Math.max(maximo, dia.getTotal());
        }

        for (RptaEstadisticasAdministrador.ResueltosPorDia dia : dias) {

            LinearLayout columna = new LinearLayout(requireContext());

            columna.setOrientation(LinearLayout.VERTICAL);
            columna.setGravity(Gravity.CENTER_HORIZONTAL);

            // Cantidad superior
            TextView cantidad = crearTexto(
                    String.valueOf(dia.getTotal()),
                    10,
                    "#4E7D9A"
            );

            cantidad.setGravity(Gravity.CENTER);

            columna.addView(
                    cantidad,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(18)
                    )
            );

            // Espacio para la barra
            FrameLayout espacioBarra = new FrameLayout(requireContext());

            columna.addView(
                    espacioBarra,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            0,
                            1
                    )
            );

            int altura = maximo > 0
                    ? Math.max(5, Math.round(85f * dia.getTotal() / maximo))
                    : 5;

            View barra = new View(requireContext());

            GradientDrawable fondoBarra = new GradientDrawable();

            fondoBarra.setColor(
                    dia.getTotal() > 0
                            ? Color.parseColor("#4E7D9A")
                            : Color.parseColor("#DCE8EF")
            );

            fondoBarra.setCornerRadius(dp(9));

            barra.setBackground(fondoBarra);

            FrameLayout.LayoutParams barraParams =
                    new FrameLayout.LayoutParams(
                            dp(25),
                            dp(altura),
                            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
                    );

            espacioBarra.addView(barra, barraParams);

            // Día de la semana
            TextView nombreDia = crearTexto(
                    dia.getDia(),
                    10,
                    "#71869A"
            );

            nombreDia.setGravity(Gravity.CENTER);

            columna.addView(
                    nombreDia,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(18)
                    )
            );

            binding.layoutBarrasSemana.addView(
                    columna,
                    new LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            1
                    )
            );
        }
    }


    // =====================================================
    // UTILIDADES
    // =====================================================

    private TextView crearTexto(
            String texto,
            int tamanio,
            String color) {

        TextView tv = new TextView(requireContext());

        tv.setText(texto);
        tv.setTextSize(tamanio);
        tv.setTextColor(Color.parseColor(color));

        return tv;
    }


    private int dp(float valor) {

        return (int) (
                valor * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }


    private void mostrarMensaje(String mensaje) {

        if (binding != null) {

            Snackbar.make(
                    binding.getRoot(),
                    mensaje,
                    Snackbar.LENGTH_LONG
            ).show();
        }
    }


    @Override
    public void onDestroyView() {

        super.onDestroyView();

        binding = null;
        donutChart = null;
    }


    // =====================================================
    // CLASE PARA LAS OPCIONES DEL SPINNER
    // =====================================================

    private static class SucursalFiltro {

        Integer id;
        String nombre;

        SucursalFiltro(Integer id, String nombre) {

            this.id = id;
            this.nombre = nombre;
        }

        @NonNull
        @Override
        public String toString() {

            return nombre;
        }
    }


    // =====================================================
    // CLASE PARA LOS DATOS DEL GRAFICO
    // =====================================================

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


    // =====================================================
    // VISTA PERSONALIZADA DEL GRAFICO DONUT
    // =====================================================

    private static class DonutChartView extends View {

        private final Paint paint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private List<ChartItem> items = new ArrayList<>();

        DonutChartView(Context context) {

            super(context);
        }


        void setItems(List<ChartItem> items) {

            this.items = items != null
                    ? new ArrayList<>(items)
                    : new ArrayList<>();

            invalidate();
        }


        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float densidad = getResources()
                    .getDisplayMetrics().density;

            float grosor = 18 * densidad;

            float centroX = getWidth() / 2f;
            float centroY = getHeight() / 2f;

            float radio = Math.min(
                    getWidth(),
                    getHeight()
            ) / 2f - grosor;

            RectF ovalo = new RectF(
                    centroX - radio,
                    centroY - radio,
                    centroX + radio,
                    centroY + radio
            );

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(grosor);
            paint.setStrokeCap(Paint.Cap.ROUND);

            int total = 0;

            for (ChartItem item : items) {
                total += item.total;
            }

            // Fondo del anillo
            if (total == 0) {

                paint.setColor(Color.parseColor("#E5EDF2"));

                canvas.drawArc(
                        ovalo,
                        0,
                        360,
                        false,
                        paint
                );

                return;
            }

            // Dibujar cada segmento
            float anguloInicial = -90f;

            for (ChartItem item : items) {

                if (item.total <= 0) continue;

                float barrido = item.total * 360f / total;

                paint.setColor(item.color);

                canvas.drawArc(
                        ovalo,
                        anguloInicial,
                        Math.max(0, barrido - 2),
                        false,
                        paint
                );

                anguloInicial += barrido;
            }
        }
    }


    @Override
    public void onResume() {

        super.onResume();

        refrescoReportes.iniciar();
    }

    @Override
    public void onPause() {

        refrescoReportes.detener();

        super.onPause();
    }

}
