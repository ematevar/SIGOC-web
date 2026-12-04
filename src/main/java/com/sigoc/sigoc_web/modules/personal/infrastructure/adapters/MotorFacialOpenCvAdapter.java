package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.personal.domain.models.DeteccionRostro;
import com.sigoc.sigoc_web.modules.personal.domain.models.EmbeddingFacial;
import com.sigoc.sigoc_web.modules.personal.domain.models.PuntoFacial;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.MotorReconocimientoFacialPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.Size;
import org.opencv.objdetect.FaceDetectorYN;
import org.opencv.objdetect.FaceRecognizerSF;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;

/**
 * Detección YuNet y embeddings SFace. La librería nativa y los modelos se cargan en el primer uso;
 * las instancias de OpenCV no son seguras entre hilos, por lo que se prestan desde un pool pequeño.
 */
public class MotorFacialOpenCvAdapter implements MotorReconocimientoFacialPort {

    public static final String MODELO_DETECTOR = "face_detection_yunet_2023mar.onnx";
    public static final String MODELO_RECONOCEDOR = "face_recognition_sface_2021dec.onnx";
    static final String NO_DISPONIBLE = "Motor biométrico no disponible.";
    private static final Logger log = LoggerFactory.getLogger(MotorFacialOpenCvAdapter.class);
    private static final int TAMANO_POOL = 2;

    private static volatile boolean libreriaCargada;

    private record Instancia(FaceDetectorYN detector, FaceRecognizerSF reconocedor) {
    }

    private final Path detector;
    private final Path reconocedor;
    private final Semaphore turnos = new Semaphore(TAMANO_POOL, true);
    private final ConcurrentLinkedQueue<Instancia> libres = new ConcurrentLinkedQueue<>();
    private volatile boolean fallaNativa;

    public MotorFacialOpenCvAdapter(Path directorioModelos) {
        this.detector = directorioModelos.resolve(MODELO_DETECTOR);
        this.reconocedor = directorioModelos.resolve(MODELO_RECONOCEDOR);
    }

    @Override
    public boolean disponible() {
        return !fallaNativa && Files.isRegularFile(detector) && Files.isRegularFile(reconocedor);
    }

    @Override
    public String modelo() {
        return "SFACE-2021DEC";
    }

    @Override
    public Optional<DeteccionRostro> analizar(byte[] imagenJpeg) {
        if (!disponible()) {
            throw new ServicioNoDisponibleException(NO_DISPONIBLE);
        }
        BufferedImage imagen = DecodificadorJpeg.decodificar(imagenJpeg).orElse(null);
        if (imagen == null) {
            return Optional.empty();
        }
        try {
            turnos.acquire();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException(NO_DISPONIBLE, ex);
        }
        Instancia instancia = null;
        try {
            instancia = libres.poll();
            if (instancia == null) {
                instancia = crearInstancia();
            }
            return detectar(instancia, imagen);
        } finally {
            if (instancia != null) {
                libres.offer(instancia);
            }
            turnos.release();
        }
    }

    private Instancia crearInstancia() {
        try {
            cargarLibreria();
            return new Instancia(
                    FaceDetectorYN.create(detector.toString(), "", new Size(320, 320), 0.8f, 0.3f, 50),
                    FaceRecognizerSF.create(reconocedor.toString(), ""));
        } catch (Exception | LinkageError ex) {
            fallaNativa = true;
            log.error("No se pudo inicializar OpenCV o sus modelos faciales", ex);
            throw new ServicioNoDisponibleException(NO_DISPONIBLE, ex);
        }
    }

    private static synchronized void cargarLibreria() {
        if (!libreriaCargada) {
            nu.pattern.OpenCV.loadLocally();
            libreriaCargada = true;
        }
    }

    private Optional<DeteccionRostro> detectar(Instancia instancia, BufferedImage imagen) {
        Mat origen = aMat(imagen);
        Mat rostros = new Mat();
        Mat alineado = new Mat();
        Mat vector = new Mat();
        try {
            instancia.detector().setInputSize(new Size(origen.cols(), origen.rows()));
            instancia.detector().detect(origen, rostros);
            if (rostros.empty() || rostros.rows() != 1) {
                return Optional.empty();
            }
            // Fila YuNet: caja (0-3), cinco puntos (4-13) y puntaje (14).
            float[] fila = new float[rostros.cols()];
            rostros.get(0, 0, fila);
            instancia.reconocedor().alignCrop(origen, rostros.row(0), alineado);
            instancia.reconocedor().feature(alineado, vector);
            float[] valores = new float[(int) vector.total()];
            vector.get(0, 0, valores);
            return Optional.of(new DeteccionRostro(
                    new PuntoFacial(fila[4], fila[5]), new PuntoFacial(fila[6], fila[7]),
                    new PuntoFacial(fila[8], fila[9]), new PuntoFacial(fila[10], fila[11]),
                    new PuntoFacial(fila[12], fila[13]), Math.min(1, fila[14]), new EmbeddingFacial(valores)));
        } finally {
            origen.release();
            rostros.release();
            alineado.release();
            vector.release();
        }
    }

    private static Mat aMat(BufferedImage imagen) {
        BufferedImage bgr = new BufferedImage(imagen.getWidth(), imagen.getHeight(), BufferedImage.TYPE_3BYTE_BGR);
        Graphics2D g = bgr.createGraphics();
        try {
            g.drawImage(imagen, 0, 0, null);
        } finally {
            g.dispose();
        }
        Mat mat = new Mat(bgr.getHeight(), bgr.getWidth(), CvType.CV_8UC3);
        mat.put(0, 0, ((DataBufferByte) bgr.getRaster().getDataBuffer()).getData());
        return mat;
    }
}
