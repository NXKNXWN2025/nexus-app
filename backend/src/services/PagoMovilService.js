const axios = require('axios');

class PagoMovilService {
  constructor() {
    this.baseUrl = process.env.FINTECH_C2P_URL;
    this.apiKey = process.env.FINTECH_API_KEY;
    this.merchantId = process.env.FINTECH_MERCHANT_ID;
  }

  async processC2P({ id_document, phone_number, bank_code, otp, amount, merchantTradeNo }) {
    try {
      const payload = {
        merchant_id: this.merchantId,
        transaction_id: merchantTradeNo,
        amount: amount,
        currency: 'VES',
        payer: {
          document: id_document,
          phone: phone_number,
          bank_code: bank_code,
          otp: otp
        }
      };

      const response = await axios.post(`${this.baseUrl}/api/v1/c2p/charge`, payload, {
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${this.apiKey}`
        },
        timeout: 15000 // timeout obligatorio para evitar que el request quede colgado
      });

      if (response.data && response.data.status === 'APPROVED') {
        return {
          success: true,
          referenceId: response.data.bank_reference, 
          message: 'Pago móvil aprobado',
          rawResponse: response.data
        };
      }

      return {
        success: false,
        error: response.data?.message || 'Fondos insuficientes o transacción rechazada',
        code: response.data?.code || 'DECLINED'
      };

    } catch (error) {
      console.error('PagoMovil C2P Error:', error?.response?.data || error.message);
      
      let errorMsg = 'Error en el procesamiento del pago';
      if (error.code === 'ECONNABORTED') errorMsg = 'Timeout: El banco tardó en responder';
      else if (error.response?.data?.message) errorMsg = error.response.data.message;

      return {
        success: false,
        error: errorMsg,
        code: error.response?.status || 500
      };
    }
  }
}

module.exports = new PagoMovilService();
