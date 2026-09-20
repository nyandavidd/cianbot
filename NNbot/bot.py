"""Telegram-бот: сбор данных о квартире и предсказание цены через ML-модель."""

import asyncio
import logging
import os
from typing import Any

import psycopg2
from aiogram import Bot, Dispatcher, F, types
from aiogram.filters import Command
from aiogram.fsm.context import FSMContext
from aiogram.fsm.state import State, StatesGroup
from aiogram.types import KeyboardButton, ReplyKeyboardMarkup
from apscheduler.schedulers.asyncio import AsyncIOScheduler
from dotenv import load_dotenv
from joblib import load

from db_connect import get_db_connection
from mappings import build_features_dataframe
from model_trainer import daily_update

# Настройка логирования
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

# Загрузка переменных окружения
load_dotenv()

# Загрузка модели
try:
    model = load('forest24.joblib')
    logger.info("Model loaded successfully")
except (OSError, ValueError, TypeError, EOFError) as e:
    logger.error("Error loading model: %s", e)
    raise
except Exception as e:  # pylint: disable=broad-exception-caught
    logger.error("Unexpected error loading model: %s", e)
    raise

# Инициализация бота и диспетчера
bot = Bot(token=os.getenv('BOT_TOKEN'))
dp = Dispatcher()

# Инициализация планировщика
scheduler = AsyncIOScheduler()

# Состояния FSM


class ApartmentStates(StatesGroup):
    """Состояния FSM диалога добавления квартиры в боте."""

    waiting_for_location = State()
    waiting_for_building_type = State()
    waiting_for_apartment_type = State()
    waiting_for_floor_number = State()
    waiting_for_floors_count = State()
    waiting_for_rooms_count = State()
    waiting_for_total_area = State()
    waiting_for_kitchen_area = State()

# Клавиатуры


def get_building_type_keyboard():
    """
    Докстринг
    """
    keyboard = ReplyKeyboardMarkup(
        keyboard=[
            [KeyboardButton(text="Кирпичный")],
            [KeyboardButton(text="Монолитный")],
            [KeyboardButton(text="Панельный")],
            [KeyboardButton(text="Блочный")],
            [KeyboardButton(text="Деревянный")],
            [KeyboardButton(text="Другое")],
        ],
        resize_keyboard=True,
    )
    return keyboard


def get_apartment_type_keyboard():
    """
        Докстринг
    """
    keyboard = ReplyKeyboardMarkup(
        keyboard=[
            [KeyboardButton(text="Новостройка")],
            [KeyboardButton(text="Вторичное жильё")]
        ],
        resize_keyboard=True
    )
    return keyboard

# Подключение к базе данных



def predict_price(data: dict[str, Any]) -> float:
    """
    Предсказывает стоимость квартиры на основе входных данных
    """
    try:
        logger.info("Input data for prediction: %s", data)

        features = build_features_dataframe(data)

        print(features)
        logger.info("Features DataFrame: %s", features)

        # Делаем предсказание
        predicted_price = model.predict(features)[0]
        return float(predicted_price)

    except (KeyError, ValueError, TypeError) as e:
        logger.error("Error in price prediction: %s", e)
        logger.error("Error details: %s: %s", type(e).__name__, str(e))
        raise
    except Exception as e:  # pylint: disable=broad-exception-caught
        logger.error("Unexpected error in price prediction: %s", e)
        raise

# Обработчики команд


@dp.message(Command("start"))
async def cmd_start(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    await message.answer(
        "Привет! Я помогу вам добавить информацию о вашей квартире. "
        "Пожалуйста, отправьте геолокацию квартиры."
    )
    await state.set_state(ApartmentStates.waiting_for_location)


@dp.message(ApartmentStates.waiting_for_location, F.location)
async def process_location(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    location = message.location
    await state.update_data(
        latitude=location.latitude,
        longitude=location.longitude
    )
    await message.answer(
        "Отлично! Теперь выберите тип дома:",
        reply_markup=get_building_type_keyboard()
    )
    await state.set_state(ApartmentStates.waiting_for_building_type)


@dp.message(ApartmentStates.waiting_for_building_type)
async def process_building_type(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    building_types = ["Кирпичный", "Монолитный",
                      "Панельный", "Блочный", "Деревянный", "Другое"]
    if message.text not in building_types:
        await message.answer("Пожалуйста, выберите тип дома из предложенных вариантов.")
        return

    await state.update_data(building_type=message.text)
    await message.answer(
        "Выберите тип квартиры:",
        reply_markup=get_apartment_type_keyboard()
    )
    await state.set_state(ApartmentStates.waiting_for_apartment_type)


@dp.message(ApartmentStates.waiting_for_apartment_type)
async def process_apartment_type(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    apartment_types = ["Новостройка", "Вторичное жильё"]
    if message.text not in apartment_types:
        await message.answer("Пожалуйста, выберите тип квартиры из предложенных вариантов.")
        return

    await state.update_data(apartment_type=message.text)
    await message.answer(
        "Введите номер этажа квартиры:",
        reply_markup=types.ReplyKeyboardRemove()
    )
    await state.set_state(ApartmentStates.waiting_for_floor_number)


@dp.message(ApartmentStates.waiting_for_floor_number)
async def process_floor_number(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    try:
        floor_number = int(message.text)
        if floor_number <= 0:
            raise ValueError
        await state.update_data(floor_number=floor_number)
        await message.answer("Введите общее количество этажей в доме:")
        await state.set_state(ApartmentStates.waiting_for_floors_count)
    except ValueError:
        await message.answer("Пожалуйста, введите корректный номер этажа (положительное число).")


@dp.message(ApartmentStates.waiting_for_floors_count)
async def process_floors_count(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    try:
        floors_count = int(message.text)
        if floors_count <= 0:
            raise ValueError
        await state.update_data(floors_count=floors_count)
        await message.answer("Введите количество комнат:")
        await state.set_state(ApartmentStates.waiting_for_rooms_count)
    except ValueError:
        await message.answer("Введите корректное количество этажей (положительное число).")


@dp.message(ApartmentStates.waiting_for_rooms_count)
async def process_rooms_count(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    try:
        rooms_count = int(message.text)
        if rooms_count <= 0:
            raise ValueError
        await state.update_data(rooms_count=rooms_count)
        await message.answer("Введите общую площадь квартиры (в кв.м):")
        await state.set_state(ApartmentStates.waiting_for_total_area)
    except ValueError:
        await message.answer("Ввведите корректное количество комнат (пол. число).")


@dp.message(ApartmentStates.waiting_for_total_area)
async def process_total_area(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    try:
        total_area = float(message.text)
        if total_area <= 0:
            raise ValueError
        await state.update_data(total_area=total_area)
        await message.answer("Введите площадь кухни (в кв.м):")
        await state.set_state(ApartmentStates.waiting_for_kitchen_area)
    except ValueError:
        await message.answer("Пожалуйста, введите корректную площадь (положительное число).")


@dp.message(ApartmentStates.waiting_for_kitchen_area)
async def process_kitchen_area(message: types.Message, state: FSMContext):
    """
        Докстринг
    """
    try:
        kitchen_area = float(message.text)
        if kitchen_area <= 0:
            raise ValueError

        # Получаем все данные из состояния
        data = await state.get_data()
        # Добавляем kitchen_area в словарь данных
        data['kitchen_area'] = kitchen_area

        try:
            predicted_price = predict_price(data)
        except (KeyError, ValueError, TypeError) as e:
            logger.error("Prediction error: %s", e)
            await message.answer(
                "❌ Не удалось рассчитать стоимость. "
                "Проверьте введённые данные и попробуйте снова (/start)."
            )
        except Exception as e:  # pylint: disable=broad-exception-caught
            logger.error("Unexpected prediction error: %s", e)
            await message.answer(
                "❌ Произошла непредвиденная ошибка при расчёте стоимости. "
                "Попробуйте позже (/start)."
            )
        else:
            try:
                conn = get_db_connection()
                cur = conn.cursor()

                cur.execute("""
                    INSERT INTO user_apartments (
                        user_id, latitude, longitude, building_type, apartment_type,
                        floor_number, floors_count, rooms_count, total_area, kitchen_area,
                        predicted_price
                    ) VALUES (
                        %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s
                    )
                """, (
                    message.from_user.id,
                    data['latitude'],
                    data['longitude'],
                    data['building_type'],
                    data['apartment_type'],
                    data['floor_number'],
                    data['floors_count'],
                    data['rooms_count'],
                    data['total_area'],
                    data['kitchen_area'],
                    predicted_price
                ))

                conn.commit()
                cur.close()
                conn.close()

                formatted_price = f"{predicted_price:,.0f}".replace(",", " ")

                await message.answer(
                    f"✅ Данные о квартире успешно сохранены!\n\n"
                    f"Предсказанная стоимость квартиры: {formatted_price} ₽\n\n"
                    f"Вы можете добавить ещё одну квартиру, отправив команду /start"
                )

            except psycopg2.Error as e:
                logger.error("Database error: %s", e)
                await message.answer(
                    "❌ Произошла ошибка при сохранении данных. "
                    "Пожалуйста, попробуйте позже или обратитесь к администратору."
                )
            except Exception as e:  # pylint: disable=broad-exception-caught
                logger.error("Unexpected error while saving apartment: %s", e)
                await message.answer(
                    "❌ Произошла непредвиденная ошибка. "
                    "Пожалуйста, попробуйте позже или обратитесь к администратору."
                )

        await state.clear()

    except ValueError:
        await message.answer("Пожалуйста, введите корректную площадь кухни (положительное число).")

# Запуск бота


async def main():
    """
        Докстринг
    """
    # Запускаем планировщик для ежедневного обновления
    scheduler.add_job(
        daily_update,
        'cron',
        hour=0,  # Запуск в полночь
        minute=0,
        id='daily_update'
    )
    scheduler.start()

    # Запускаем бота
    await dp.start_polling(bot)

if __name__ == '__main__':
    asyncio.run(main())
