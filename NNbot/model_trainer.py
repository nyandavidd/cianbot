"""Ежедневное дообучение модели и обновление предсказаний в PostgreSQL."""

import logging
import os
from datetime import datetime, timedelta

import pandas as pd
import psycopg2
from aiogram import Bot
from aiogram.exceptions import TelegramAPIError
from dotenv import load_dotenv
from joblib import dump, load

from db_connect import get_db_connection
from mappings import build_features_dataframe, map_training_dataframe

# Настройка логирования
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

load_dotenv()

bot = Bot(token=os.getenv('BOT_TOKEN'))





def load_training_data():
    """
    Загружает данные для обучения из таблицы apartments
    """
    try:
        conn = get_db_connection()
        cur = conn.cursor()

        # Получаем данные за последние 30 дней:
        thirty_days_ago = (datetime.now() - timedelta(days=30)
                           ).strftime('%Y-%m-%d')

        cur.execute("""
            SELECT
                latitude, longitude, building_material_type, category,
                floor_number, floors_count, rooms_count, area, area_kitchen,
                price
            FROM apartments
            WHERE time_creation >= %s
            AND price IS NOT NULL
            AND area IS NOT NULL
            AND area_kitchen IS NOT NULL
        """, (thirty_days_ago,))

        data = cur.fetchall()
        cur.close()
        conn.close()

        if not data:
            logger.warning("No training data found")
            return None

        df = map_training_dataframe(pd.DataFrame(data))

        X = df.drop('price', axis=1)
        y = df['price']

        return X, y

    except (psycopg2.Error, ValueError, KeyError, TypeError) as e:
        logger.error("Error loading training data: %s", e)
        return None
    except Exception as e:  # pylint: disable=broad-exception-caught
        logger.error("Unexpected error loading training data: %s", e)
        return None


def retrain_model():
    """
    Дообучает модель на новых данных
    """
    try:
        # Загружаем текущую модель
        price_model = load('forest24.joblib')

        # Загружаем данные для обучения
        data = load_training_data()
        if data is None:
            logger.warning("No data for retraining")
            return False

        X, y = data

        # Дообучаем модель
        price_model.fit(X, y)
        # Сохраняем:
        dump(price_model, 'forest24.joblib')
        logger.info("Model retrained successfully")
        return True

    except (OSError, ValueError, TypeError) as e:
        logger.error("Error retraining model: %s", e)
        return False
    except Exception as e:  # pylint: disable=broad-exception-caught
        logger.error("Unexpected error retraining model: %s", e)
        return False


async def update_user_predictions():
    """
    Обновляет предсказания для всех квартир пользователей
    """
    try:
        conn = get_db_connection()
        cur = conn.cursor()

        price_model = load('forest24.joblib')

        # Получаем все квартиры пользователей
        cur.execute("""
            SELECT id, user_id, latitude, longitude, building_type, apartment_type,
                   floor_number, floors_count, rooms_count, total_area, kitchen_area,
                   predicted_price
            FROM user_apartments
        """)

        user_apartments = cur.fetchall()

        for apartment in user_apartments:
            features = build_features_dataframe(apartment)

            new_price = float(price_model.predict(features)[0])
            old_price = apartment['predicted_price']

            # Если цена изменилась более чем на 5% - обновляем цену в БД
            if old_price is None or abs(new_price - old_price) / old_price > 0.05:
                cur.execute("""
                    UPDATE user_apartments
                    SET predicted_price = %s
                    WHERE id = %s
                """, (new_price, apartment['id']))

                # Уведомляем пользователя:
                formatted_old_price = (
                    f"{old_price:,.0f}".replace(",", " ")
                    if old_price
                    else "не была определена"
                )
                formatted_new_price = f"{new_price:,.0f}".replace(",", " ")

                message = (
                    f"📊 Обновление предсказанной стоимости квартиры!\n\n"
                    f"Старая стоимость: {formatted_old_price} ₽\n"
                    f"Новая стоимость: {formatted_new_price} ₽\n\n"
                    f"Изменение: {((new_price - old_price) / old_price * 100):.1f}%"
                    if old_price else ""
                )
                try:
                    await bot.send_message(apartment['user_id'], message)
                except TelegramAPIError as e:
                    logger.error(
                        "Error sending notification to user %s: %s",
                        apartment["user_id"],
                        e,
                    )
                except Exception as e:  # pylint: disable=broad-exception-caught
                    logger.error(
                        "Unexpected error sending notification to user %s: %s",
                        apartment["user_id"],
                        e,
                    )

        conn.commit()
        cur.close()
        conn.close()
        logger.info("User predictions updated successfully")
        return True

    except (psycopg2.Error, OSError, ValueError, KeyError, TypeError) as e:
        logger.error("Error updating user predictions: %s", e)
        return False
    except Exception as e:  # pylint: disable=broad-exception-caught
        logger.error("Unexpected error updating user predictions: %s", e)
        return False


async def daily_update():
    """
    Выполняет ежедневное обновление модели и предсказаний
    """
    logger.info("Starting daily update")

    if retrain_model():
        await update_user_predictions()

    logger.info("Daily update completed")
