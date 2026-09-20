"""Проверка CSV-файла data3_no_date.csv."""

import pandas as pd

# Читаем только первую строку CSV файла
df = pd.read_csv('data3_no_date.csv', nrows=1)
print("Columns in data3_no_date.csv:")
print(df.columns.tolist())
