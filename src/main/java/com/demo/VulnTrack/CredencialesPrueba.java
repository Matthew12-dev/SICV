package com.demo.VulnTrack;

import java.util.Map;

/**
 * Exclusivamente cuentas de demostración interna. Las contraseñas no se almacenan aquí.
 */
public final class CredencialesPrueba {
    private CredencialesPrueba() {
    }

    public static final Map<String, String> HASHES = Map.of(
            "fernando.racchumi.v", "pbkdf2-sha256$600000$61EeY0sUKykMaUe3yb7lgQ==$WOR44MngISj3cUrmHIXNrzCwMSyugV26S+JJowBTtLw=",
            "jostin.apaza.v", "pbkdf2-sha256$600000$lIAXaaabCFB5foED7KHAUg==$cfb4NFpkL1JmcpEkgxME42ZZkoFSyJpcrOXVQ68K5LM=",
            "matias.adauto.b", "pbkdf2-sha256$600000$cx27Qs5gBK0Qw/0+RDwsCg==$KPEgd9tfsjtD504xpJCwyFNQXlBE/JQ6HZK+pYBl9JQ=");
}
