require('dotenv').config();
const nodemailer = require('nodemailer');

async function sendTestEmail() {
    const user = process.env.IMAP_USER;
    const pass = process.env.IMAP_PASSWORD;

    if (!user || !pass) {
        console.error("Missing credentials in .env");
        process.exit(1);
    }

    // Configurar el transporte SMTP de Gmail
    const transporter = nodemailer.createTransport({
        service: 'gmail',
        auth: {
            user: user,
            pass: pass
        }
    });

    const mailOptions = {
        from: `"Nexus AI Sistema de Pagos" <${user}>`,
        to: user, // Enviártelo a ti mismo
        subject: 'Prueba de Automatización P2P - Nexus',
        text: '¡Hola! Este es un correo de prueba generado por el servidor de Nexus AI.\n\nSi estás leyendo esto, significa que el servidor tiene acceso perfecto para enviar y leer correos.\n\nA partir de ahora, este correo simulará las notificaciones bancarias de Pago Móvil para activar tus cuentas Premium automáticamente.\n\n-- Nexus AI'
    };

    try {
        console.log(`Enviando correo de prueba a ${user}...`);
        const info = await transporter.sendMail(mailOptions);
        console.log('¡Correo enviado exitosamente!');
        console.log('ID del mensaje:', info.messageId);
    } catch (error) {
        console.error('Error al enviar el correo:', error);
    }
}

sendTestEmail();
