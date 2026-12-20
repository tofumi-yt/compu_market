# Compu Market

Учебный интернет-магазин компьютерных комплектующих и периферии на Java 17, Spring Boot и PostgreSQL. Проект включает REST API, каталог, корзину, оформление заказов, конфигуратор ПК, личный кабинет и панель администратора.

## Скриншоты

<img width="977" height="509" alt="image" src="https://github.com/user-attachments/assets/4d1ee459-def8-49b2-aaf4-8305b7c2d4c6" />
<img width="988" height="744" alt="image" src="https://github.com/user-attachments/assets/aa3f12f7-efe5-435a-828c-6adca5311da9" />



## Что используется

- Java 17, Spring Boot 3.4.5, Spring Web, Spring JDBC (`JdbcTemplate`), Maven.
- PostgreSQL; DDL и миграции находятся в `src/main/resources/schema.sql`.
- HTML, CSS и JavaScript для интерфейса; Jackson для JSON.
- Leaflet и OpenStreetMap для выбора точки доставки.
- Docker Compose для запуска приложения вместе с PostgreSQL.

## Структура

- `model/` — доменные модели `Product`, `Customer`, `StoreOrder`, `OrderItem`.
- `controller/StoreController.java` — HTTP-маршруты, HTTP-сессия и передача запросов сервису.
- `service/StoreService.java` — правила магазина: проверки, скидки, оформление заказов, остатки и права администратора.
- `service/StoreRepository.java` — интерфейс доступа к данным.
- `service/JdbcStoreRepository.java` — SQL и реализация интерфейса через `JdbcTemplate`.
- `src/main/resources/static/` — сайт, сценарии JavaScript, стили и изображения.
- `compose.yaml`, `Dockerfile` — контейнерный запуск.

## Цепочка оформления заказа

1. В `static/app.js` обработчик кнопки оформления собирает идентификаторы товаров, количество, адрес, способ доставки и оплаты и отправляет `POST /api/orders`.
2. `StoreController.createOrder` объединяет повторяющиеся позиции и передаёт запрос в `StoreService.placeOrder` вместе с телефоном из HTTP-сессии.
3. `StoreService` проверяет клиента, заполненность корзины и адреса, допустимое количество, наличие и остаток товара. Для проверки и списания остатка товар читается с `FOR UPDATE`.
4. Сервис рассчитывает цену с учётом скидки и доставки, формирует `StoreOrder` с позициями `OrderItem`.
5. В рамках `@Transactional` репозиторий создаёт заказ, его позиции и уменьшает остаток товаров. При ошибке транзакция откатывается.
6. Сервер возвращает номер и сумму заказа. Только после успешного ответа сайт очищает корзину и сохраняет пустое состояние в `localStorage`.

Таблицы связаны так: `customers` 1:N `orders`; `orders` 1:N `order_items`; `products` 1:N `order_items`. Поэтому `orders` и `products` имеют отношение N:M через `order_items`. Позиция заказа хранит название, количество и цену товара на момент покупки.

## Корзина

Корзина хранится в браузере в `localStorage` под ключом `compu-market-cart`. В ней находятся только ID товара и количество, а не сами товары и не заказ. `persistCart()` записывает изменения после добавления, удаления или изменения количества. При открытии сайта JavaScript сначала читает сохранённое значение и затем загружает каталог, чтобы показать названия и актуальные цены.

`localStorage` не очищается при перезапуске сайта или компьютера, поэтому корзина остаётся в том же браузерном профиле. Она не синхронизируется между устройствами и пока не хранится в PostgreSQL. После успешного оформления заказа сайт очищает её; если сервер вернул ошибку, корзина сохраняется.

## Поиск

- Поиск каталога выполняется в `static/app.js`: обработчик `#catalogSearch` обновляет запрос, а `renderProducts()` фильтрует загруженные товары по названию, категории, метке и пути изображения.
- Поиск в шапке формирует подсказки в `renderSearchSuggestions()` по уже загруженному списку. Нажатие на подсказку открывает страницу товара.
- API также принимает `GET /api/products?q=...`. Контроллер передаёт параметр в сервис, репозиторий выполняет SQL `name ILIKE ?`.

## Фото товаров в админ-панели

`store.image-folder` задаёт корень каталога фотографий. Локально по умолчанию используется `~/Pictures/final_project`, в Docker путь задаёт `STORE_IMAGE_FOLDER` и Compose подключает папку в контейнер как `/app/photos`.

При выборе категории форма админки вызывает `GET /api/admin/product-images?category=...`. Сервис разрешает только известные категории, перечисляет файлы подходящей папки (`processor`, `videocard`, `power_supply` и другие), оставляет изображения известных форматов и возвращает список имён и путей. Для SSD/HDD используется папка `storage`. Когда администратор выбирает фотографию, форма показывает предпросмотр; при сохранении в товар записывается путь картинки. Отдельный маршрут отдаёт файл, проверяя категорию, расширение и путь внутри разрешённой папки.

Фото, уже включённые в проект, лежат в `src/main/resources/static/images/`. Для выбора новых фото скопируй их в подпапку соответствующей категории или укажи свою папку через `FINAL_PROJECT_IMAGES` в `.env`.

## Запуск через Docker Compose

Нужен Docker Desktop с включённым движком. Docker Compose создаст контейнер приложения и PostgreSQL; таблицы и демонстрационный каталог инициализируются при старте Spring Boot.

1. Скопируй `.env.example` в `.env`.
2. Измени `POSTGRES_PASSWORD` на свой пароль. Для Windows можешь указать `FINAL_PROJECT_IMAGES=C:/Users/Имя/Pictures/final_project`; путь должен содержать подпапки категорий.
3. В терминале IntelliJ или PowerShell из папки проекта выполни:

```bash
docker compose up --build
```

4. Открой `http://localhost:8080`. Демо-вход администратора: имя и номер из `ADMIN_NAME` и `ADMIN_PHONE` в `.env`.

Остановить контейнеры: `Ctrl+C`, затем `docker compose down`. Данные PostgreSQL остаются в именованном томе `postgres_data`. Удалить контейнеры вместе со всеми данными БД можно командой `docker compose down -v` — это действие необратимо для локальных данных.

Если порт 8080 занят, поменяй `APP_PORT` в `.env`, например на `8081`, и открой `http://localhost:8081`.

## Запуск без Docker

Нужны JDK 17, PostgreSQL Server и IntelliJ IDEA или Maven. pgAdmin — это клиент для управления PostgreSQL, сам сервер он не заменяет.

Создай БД `compu_market`, укажи переменные `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, затем открой `pom.xml` как Maven-проект и запусти `kg.compumarket.store.CompuMarketApplication`.

Команда Maven:

```bash
mvn spring-boot:run
```

## GitHub: публикация и загрузка преподавателем

1. Создай пустой репозиторий на GitHub. Не добавляй туда `.env`, пароли и личные данные.
2. В терминале из корня проекта выполни команды, подставив URL своего репозитория:

```bash
git init
git add .
git commit -m "Initial Compu Market project"
git branch -M main
git remote add origin https://github.com/ИМЯ/ИМЯ-РЕПОЗИТОРИЯ.git
git push -u origin main
```

3. Преподаватель клонирует репозиторий, создаёт `.env` из `.env.example`, при желании указывает путь к своим фотографиям и запускает `docker compose up --build`.

## Демо-вход и ограничения

- Администратор: `ADMIN_NAME` и `ADMIN_PHONE` из `.env`; значения по умолчанию — `admin` и `123456`.
- Покупатель регистрируется по имени и номеру телефона.
- Учебная авторизация не использует пароль и SMS-подтверждение.
- «Оплата картой» здесь означает оплату картой при получении; интернет-эквайринг не подключён.
- Карта доставки использует публичные тайлы OpenStreetMap и требует интернет.

## HTTP API

Все маршруты имеют префикс `/api`; данные передаются в JSON.

| Метод | Маршрут | Назначение |
|---|---|---|
| `GET` | `/api/products` | Каталог; параметры `category` и `q` |
| `POST` | `/api/auth/register` | Регистрация |
| `POST` | `/api/auth/login` | Вход |
| `GET` | `/api/auth/me` | Текущий пользователь |
| `POST` | `/api/auth/logout` | Выход |
| `POST` | `/api/orders` | Оформить заказ |
| `GET` | `/api/orders/my` | История заказов клиента |
| `GET` | `/api/admin/stats` | Статистика магазина |
| `GET` | `/api/admin/orders` | Заказы для админки |
| `PATCH` | `/api/admin/orders/{id}` | Изменить статус заказа |
| `GET` | `/api/admin/product-images?category=processor` | Список фото папки категории |
| `GET` | `/api/product-images/{category}/{filename}` | Получить файл изображения |
| `POST` | `/api/admin/products` | Создать товар |
| `PUT` | `/api/admin/products/{id}` | Изменить товар |
| `DELETE` | `/api/admin/products/{id}` | Снять товар с продажи |
