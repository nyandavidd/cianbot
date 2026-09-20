"""Общие словари категорий и сбор признаков для модели цены квартиры."""

import pandas as pd

BUILDING_TYPE_MAP = {
    "Деревянный": 5,
    "Блочный": 4,
    "Кирпичный": 3,
    "Монолитный": 2,
    "Панельный": 1,
    "Другое": 0,
}

APARTMENT_TYPE_MAP = {
    "Новостройка": 0,
    "Вторичное жильё": 1,
}


def build_features_dataframe(apartment: dict) -> pd.DataFrame:
    """Одна строка признаков в формате, ожидаемом обученной моделью."""
    return pd.DataFrame([{
        "geo_lat": apartment["latitude"],
        "geo_lon": apartment["longitude"],
        "building_type": BUILDING_TYPE_MAP[apartment["building_type"]],
        "level": apartment["floor_number"],
        "levels": apartment["floors_count"],
        "rooms": apartment["rooms_count"],
        "area": apartment["total_area"],
        "kitchen_area": apartment["kitchen_area"],
        "object_type": APARTMENT_TYPE_MAP[apartment["apartment_type"]],
    }])


def map_training_dataframe(df: pd.DataFrame) -> pd.DataFrame:
    """Кодирует категориальные колонки датафрейма из таблицы apartments."""
    mapped = df.copy()
    mapped["building_material_type"] = mapped["building_material_type"].map(
        BUILDING_TYPE_MAP
    )
    mapped["category"] = mapped["category"].map(APARTMENT_TYPE_MAP)
    return mapped
