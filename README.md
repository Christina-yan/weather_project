# Семестровая работа по дисциплине «Языки программирования»

## Вариант 2. Приложение «Погода»

### Участники команды
- Дабагян Кристина Кареновна — Тимлид, HTTP API, интеграция, README, ER-диаграмма
- Пустозёрова Александра Дмитриевна — База данных, логирование, кастомные исключения
- Гуляева Арина Евгеньевна — JavaFX UI, контроллер, FXML-разметка

### **Группа:** ФИТ-251

### Описание функциональности
JavaFX-приложение для просмотра текущей погоды и прогноза на 4 дня для выбранного города. 
Использует API **openweathermap.org**:
- текущая погода (`/data/2.5/weather`);
- прогноз на 4 дня (`/data/2.5/forecast`);
- подсказки городов при вводе (`/geo/1.0/direct`).

Выбранный город сохраняется в базу данных **H2** и автоматически загружается при следующем запуске приложения. 
При вводе города отображаются до 5 подсказок. При ошибке (город не найден, сеть недоступна) выводится диалоговое окно `Alert`. 
Действия пользователя логируются в консоль (`INFO`), а предупреждения и ошибки — в файл `errors.log` (`WARN` и выше).

### Сборка и запуск

#### Требования
- JDK 25
- Maven 3.9+

#### 1. Настройка API-ключа
Скопируйте шаблон конфигурации:

```bash
cp src/main/resources/application.properties.example src/main/resources/application.properties
```

Откройте `src/main/resources/application.properties` и вставьте свой API-ключ OpenWeatherMap в поле:
```properties
weather.api.key=ВАШ_КЛЮЧ
```
> Ключ можно получить бесплатно на [openweathermap.org](https://home.openweathermap.org/api_keys).  
> Новый ключ активируется до 2 часов.  
> Файл `application.properties` добавлен в `.gitignore` и не попадает в репозиторий.

#### 2. Сборка
```bash
mvn clean compile
```

#### 3. Запуск
```bash
mvn javafx:run
```

### Параметры подключения
- **API погоды:** `https://api.openweathermap.org/data/2.5/`
- **Geocoding API:** `https://api.openweathermap.org/geo/1.0/`
- **База данных:** H2, файл `./data/weatherdb` (создаётся автоматически, схема — из `src/main/resources/schema.sql`)

### Расположение лог-файла
- `errors.log` в корне проекта (уровни `WARN`, `ERROR`).
- Информационные сообщения (`INFO`) выводятся в консоль.

### ER-диаграмма

```mermaid
erDiagram
    SAVED_CITIES {
        INT id PK
        VARCHAR city_name
        VARCHAR country
        DOUBLE lat
        DOUBLE lon
        TIMESTAMP last_updated
    }
```

### Структура проекта
- `src/main/java/app` — точка входа JavaFX (`Main`)
- `src/main/java/weather` — HTTP-клиент и DTO (`WeatherApiClient`, `CurrentWeather`, `ForecastDay`, `CitySuggestion`)
- `src/main/java/database` — работа с H2 (`DbConnection`, `CityDao`)
- `src/main/java/exceptions` — кастомные исключения (`WeatherApiException`, `DatabaseException`, `CityNotFoundException`)
- `src/main/java/ui` — контроллер (`MainController`) и FXML (`src/main/resources/ui/main.fxml`)
- `src/main/resources` — конфигурация (`application.properties.example`, `logback.xml`, `schema.sql`)
```
