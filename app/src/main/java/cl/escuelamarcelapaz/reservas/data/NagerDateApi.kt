package cl.escuelamarcelapaz.reservas.data

import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path

data class ChileHoliday(
    val date: String? = null,
    val name: String? = null,
    val holidayTypes: List<String>? = null
)

interface NagerDateApi {
    @GET("api/v4/Holidays/{countryCode}/{year}")
    fun getHolidays(
        @Path("countryCode") countryCode: String,
        @Path("year") year: Int
    ): Call<List<ChileHoliday>>
}

object NagerDateClient {
    val api: NagerDateApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://nagerholidays.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(NagerDateApi::class.java)
    }
}
