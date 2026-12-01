package mx.com.bandline.apptaxihgo.interfaceapi

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitCliente {
    const val BASE_URL = "https://bandline.com.mx/taxihgo/taxihgo_api/"

    val apiService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    const val PHOTON_URL = "https://photon.komoot.io/"

    val photonService: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(PHOTON_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}