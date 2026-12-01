package cinemex.controlador;

import cinemex.modelo.peliculas.FiltroGenero;
import cinemex.modelo.peliculas.IFiltroPelicula;
import cinemex.modelo.peliculas.POJOGenero;
import cinemex.modelo.peliculas.POJOPelicula;
import cinemex.catalogo.PaginaPeliculas;
import java.util.ArrayList;
import java.util.List;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;

public class CarteleraControlador extends ControladorBase {
    private enum Seccion { POPULARES, EN_CARTELERA, PROXIMAMENTE, BUSQUEDA }

    private static final POJOGenero TODOS = new POJOGenero(0, "Todos los géneros");

    @FXML private ToggleButton tglPopulares;
    @FXML private ToggleButton tglCartelera;
    @FXML private ToggleButton tglProximamente;
    @FXML private TextField txtBuscar;
    @FXML private ComboBox<POJOGenero> cmbGenero;
    @FXML private FlowPane panelPeliculas;
    @FXML private Label lblMensaje;
    @FXML private Label lblPagina;
    @FXML private Label lblTitulo;
    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;
    @FXML private ProgressIndicator progreso;

    private final ToggleGroup _grupo = new ToggleGroup();
    private Seccion _seccion = Seccion.POPULARES;
    private PaginaPeliculas _paginaActual;
    private String _textoBusqueda = "";

    @FXML
    private void initialize() {
        tglPopulares.setToggleGroup(_grupo);
        tglCartelera.setToggleGroup(_grupo);
        tglProximamente.setToggleGroup(_grupo);
        tglPopulares.setSelected(true);
        lblTitulo.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        cmbGenero.getItems().add(TODOS);
        cmbGenero.setValue(TODOS);
        cmbGenero.setOnAction(e -> mostrarPeliculas());
    }

    @Override
    protected void alIniciar() {
        cargarGeneros();
        cargar(1);
    }

    @FXML private void verPopulares() { tglPopulares.setSelected(true); cambiarSeccion(Seccion.POPULARES); }
    @FXML private void verCartelera() { tglCartelera.setSelected(true); cambiarSeccion(Seccion.EN_CARTELERA); }
    @FXML private void verProximamente() { tglProximamente.setSelected(true); cambiarSeccion(Seccion.PROXIMAMENTE); }

    @FXML
    private void buscar() {
        _textoBusqueda = txtBuscar.getText().trim();
        if (_textoBusqueda.isEmpty()) {
            lblMensaje.setText("Escribe el título de una película para buscar.");
            return;
        }
        _grupo.selectToggle(null);
        _seccion = Seccion.BUSQUEDA;
        cargar(1);
    }

    @FXML private void paginaAnterior() { cargar(_paginaActual.getPagina() - 1); }
    @FXML private void paginaSiguiente() { cargar(_paginaActual.getPagina() + 1); }

    private void cambiarSeccion(Seccion s) {
        _seccion = s;
        txtBuscar.clear();
        cargar(1);
    }

    private void cargar(int pagina) {
        progreso.setVisible(true);
        lblMensaje.setText("Cargando películas...");
        btnAnterior.setDisable(true);
        btnSiguiente.setDisable(true);
        lblTitulo.setText(tituloSeccion());
        Seccion seccion = _seccion;
        String texto = _textoBusqueda;
        enSegundoPlano(() -> {
            switch (seccion) {
                case EN_CARTELERA: return ctx.catalogo().enCartelera(pagina);
                case PROXIMAMENTE: return ctx.catalogo().proximosEstrenos(pagina);
                case BUSQUEDA: return ctx.catalogo().buscar(texto, pagina);
                default: return ctx.catalogo().populares(pagina);
            }
        }, resultado -> {
            progreso.setVisible(false);
            _paginaActual = resultado;
            mostrarPeliculas();
        }, error -> {
            progreso.setVisible(false);
            mostrarCarteleraLocal(error.getMessage());
        });
    }

    private void mostrarCarteleraLocal(String motivo) {
        List<POJOPelicula> locales;
        try {
            locales = _seccion == Seccion.BUSQUEDA
                    ? ctx.peliculas().buscar(List.of(new cinemex.modelo.peliculas.FiltroTitulo(_textoBusqueda)))
                    : ctx.peliculas().listarCartelera();
        } catch (RuntimeException e) {
            locales = List.of();
        }
        _paginaActual = null;
        panelPeliculas.getChildren().clear();
        for (POJOPelicula p : locales) {
            panelPeliculas.getChildren().add(Tarjetas.tarjeta(p, () -> abrirDetalle(p)));
        }
        lblPagina.setText("");
        lblTitulo.setText(locales.isEmpty() ? tituloSeccion() : "Cartelera de mi cine");
        lblMensaje.setText(locales.isEmpty() ? motivo
                : "La API de películas no responde. Se muestran las películas de tu cine.");
        lblMensaje.getStyleClass().setAll("label", "mensaje-error");
    }

    private void mostrarPeliculas() {
        if (_paginaActual == null) {
            return;
        }
        List<IFiltroPelicula> filtros = new ArrayList<>();
        POJOGenero genero = cmbGenero.getValue();
        if (genero != null && genero.getId() != 0) {
            filtros.add(new FiltroGenero(genero));
        }
        panelPeliculas.getChildren().clear();
        for (POJOPelicula p : _paginaActual.getPeliculas()) {
            if (filtros.stream().allMatch(f -> f.cumple(p))) {
                panelPeliculas.getChildren().add(Tarjetas.tarjeta(p, () -> abrirDetalle(p)));
            }
        }
        lblMensaje.getStyleClass().setAll("label", "mensaje");
        if (_paginaActual.getPeliculas().isEmpty()) {
            lblMensaje.setText(_seccion == Seccion.BUSQUEDA
                    ? "No se encontraron películas para \"" + _textoBusqueda + "\"."
                    : "La API no regresó películas en esta sección.");
        } else if (panelPeliculas.getChildren().isEmpty()) {
            lblMensaje.setText("Ninguna película de esta página es de " + genero + ". Prueba la siguiente página.");
        } else {
            lblMensaje.setText(_paginaActual.getTotalResultados() + " películas");
        }
        lblPagina.setText("Página " + _paginaActual.getPagina() + " de " + _paginaActual.getTotalPaginas());
        btnAnterior.setDisable(!_paginaActual.tieneAnterior());
        btnSiguiente.setDisable(!_paginaActual.tieneSiguiente());
    }

    private void cargarGeneros() {
        enSegundoPlano(() -> ctx.catalogo().generos(), generos -> {
            cmbGenero.getItems().setAll(TODOS);
            cmbGenero.getItems().addAll(generos);
            cmbGenero.setValue(TODOS);

            cmbGenero.setDisable(generos.isEmpty());
            if (generos.isEmpty()) {
                cmbGenero.setTooltip(new javafx.scene.control.Tooltip("La API no manda los géneros en esta lista."));
                return;
            }
            try {
                ctx.peliculas().sincronizarGeneros(generos);
            } catch (RuntimeException e) {
                lblMensaje.setText("Aviso: no se pudieron guardar los géneros en MySQL. " + e.getMessage());
            }
        }, error -> {
            try {
                cmbGenero.getItems().addAll(ctx.peliculas().listarGeneros());
            } catch (RuntimeException ignorada) {
            }
        });
    }

    private void abrirDetalle(POJOPelicula p) {
        ctx.navegador().ir("detalle", (DetalleControlador d) -> d.setTmdbId(p.getTmdbId()));
    }

    private String tituloSeccion() {
        switch (_seccion) {
            case EN_CARTELERA: return "En cartelera en México";
            case PROXIMAMENTE: return "Próximamente";
            case BUSQUEDA: return "Resultados para \"" + _textoBusqueda + "\"";
            default: return "Populares";
        }
    }
}
