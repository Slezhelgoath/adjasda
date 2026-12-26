package com.vcorp.concierto;

/** Letra de "Nuestra Sagrada Gala" (tiempos en ticks). */
public final class Letra {
    public static final int[] TICKS = {0, 77, 154, 230, 307, 384, 432, 480, 528, 576, 624, 672, 720, 768, 816, 864, 912, 960, 1008, 1056, 1104, 1152, 1200, 1248, 1296, 1344, 1392, 1440, 1488, 1536, 1584, 1632, 1680, 1728, 1776, 1824, 1872, 1920, 1984, 2048, 2112, 2176, 2240, 2304, 2400, 2496, 2592, 2688, 2784, 2880, 2976, 3072, 3169, 3266, 3363};
    public static final String[] LINEAS = {
        "(Ooh celestial Virgenes Corp ooh)",
        "Directamente desde la galaxia del stream",
        "Llega el evento más sagrado del año",
        "Saca tus palomitas y tu fe más ciega",
        "Esto no es un show es un milagro",
        "Saco el setup con las luces de Navidad",
        "Buscando clipear la gloria sin nada de piedad",
        "Blair está controlando todo el panel central",
        "Su visión es tan fría que parece inmortal",
        "Flint tira los dados y hackea el algoritmo",
        "Nuestra billetera vuela a su propio ritmo",
        "Nos nominaron a los premios más bizarros",
        "Y aquí estamos listos gastando los doblones gachos",
        "Gloria a Virgenes Corp hoy brillamos",
        "Con corona de oro nosotros reinamos",
        "Navidad de memes premiacion estelar",
        "Nadie en internet nos va a parar",
        "Santo es el lag que nos unió",
        "Y el baneo que nunca nos llegó",
        "Alcen sus copas griten con pasión",
        "Esta es la noche de la coronación",
        "Slash desenfunda la espada de su ingenio",
        "Reclamando con orgullo su más grande premio",
        "Y Aaron riendo se roba la cámara",
        "Mientras Cypher programa una matrix desalmada",
        "Cinco locos jugando a ser los reyes magos",
        "Recibiendo el hate pero ignorando los tragos",
        "Subimos de nivel en está noche de gala",
        "Virgenes Corp vuela con su propia ala",
        "Gloria a Virgenes Corp hoy brillamos",
        "Con corona de oro nosotros reinamos",
        "Navidad de memes premiacion estelar",
        "Nadie en internet nos va a parar",
        "Santo es el lag que nos unió",
        "Y el baneo que nunca nos llegó",
        "Alcen sus copas griten con pasión",
        "Esta es la noche de la coronación",
        "(Oh Blair danos tu gran sabiduría)",
        "(Oh Flint bendice nuestra economía)",
        "(Oh Slash corta el hate con tu verdad)",
        "(Oh Aaron y Cypher traigan la deidad)",
        "Que caiga la nieve que suene el foley",
        "Somos los reyes de este lobby",
        "Gloria a Virgenes Corp hoy brillamos",
        "Con corona de oro nosotros reinamos",
        "Navidad de memes premiacion estelar",
        "Nadie en internet nos va a parar",
        "Santo es el lag que nos unió",
        "Y el baneo que nunca nos llegó",
        "Alcen sus copas griten con pasión",
        "Esta es la noche de la coronación",
        "Y asi termina la sagrada transmisión",
        "Virgenes Corp se despide con honor",
        "Feliz Navidad a todos los mortales",
        "(Ooh amen)"
    };

    public static int indice(double t) {
        int i = 0;
        while (i + 1 < TICKS.length && TICKS[i + 1] <= t) i++;
        return i;
    }
}
