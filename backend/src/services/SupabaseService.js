const axios = require('axios');

/**
 * Servicio para conectar con la API REST de Supabase.
 * Permite actualizar la base de datos de usuarios (ej. activar premium)
 * sin requerir el SDK completo de Supabase en el backend.
 */
class SupabaseService {
    constructor() {
        this.baseUrl = process.env.SUPABASE_URL;
        this.serviceKey = process.env.SUPABASE_SERVICE_KEY;
    }

    /**
     * Activa el estatus Premium de un usuario en la tabla 'profiles' de Supabase.
     * @param {string} userId - El ID del usuario en Supabase (puede ser su UUID o Cédula dependiendo de tu esquema)
     * @returns {Promise<boolean>} - True si fue exitoso, false en caso contrario
     */
    async activatePremiumUser(userId) {
        if (!this.baseUrl || !this.serviceKey) {
            console.error("Supabase credentials missing");
            return false;
        }

        try {
            console.log(`[Supabase] Intentando activar Premium para el usuario: ${userId}`);
            
            const response = await axios({
                method: 'PATCH',
                // Endpoint REST de Supabase para actualizar la tabla 'profiles' donde id == userId
                url: `${this.baseUrl}/rest/v1/profiles?id=eq.${userId}`,
                headers: {
                    'apikey': this.serviceKey,
                    'Authorization': `Bearer ${this.serviceKey}`,
                    'Content-Type': 'application/json',
                    // Prefer: return=representation devuelve el objeto modificado para confirmar
                    'Prefer': 'return=representation'
                },
                data: {
                    is_premium: true
                }
            });

            if (response.status >= 200 && response.status < 300) {
                // Si el array está vacío, significa que el usuario no existía en la BD
                if (response.data && response.data.length === 0) {
                    console.error(`[Supabase] El usuario ${userId} no se encontró en la tabla profiles.`);
                    return false;
                }
                
                console.log(`[Supabase] ✅ Premium activado exitosamente para el usuario: ${userId}`);
                return true;
            } else {
                console.error(`[Supabase] Error inesperado en la activación: ${response.status} ${response.statusText}`);
                return false;
            }

        } catch (error) {
            if (error.response) {
                console.error(`[Supabase] Error API al activar usuario ${userId}:`, error.response.status, error.response.data);
            } else {
                console.error(`[Supabase] Error de red/desconocido al activar usuario ${userId}:`, error.message);
            }
            return false;
        }
    }
}

module.exports = new SupabaseService();
