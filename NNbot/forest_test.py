"""Обучение RandomForest на CSV и оценка метрик качества модели."""
import threading
import time

import numpy as np
import pandas as pd
import psutil
from sklearn.ensemble import RandomForestRegressor
from sklearn.metrics import (
    mean_absolute_error,
    r2_score,
    root_mean_squared_error,
)
from sklearn.model_selection import train_test_split

# Загрузка данных

df = pd.read_csv("second_verse.csv")
print(f"Датасет прочитал, длина: {len(df)} строк")
df_train, df_test = train_test_split(
    df,
    test_size=0.2,
    random_state=42,
)

X_train = df_train.drop(["price"], axis=1)
y_train = df_train["price"]
X_test = df_test.drop(["price"], axis=1)
y_test = df_test["price"]


# Мониторинг CPU процесса
process = psutil.Process()
cpu_samples = []
monitoring = True
def monitor_cpu():
    """
    Замеряет загрузку текущего процесса.
    100% = одно полностью загруженное ядро.

    Если модель использует 14 потоков,
    значения могут достигать ~1400%.
    """
    while monitoring:
        cpu_samples.append(
            process.cpu_percent(interval=0.5)
        )


# Обучение модели
n_estimators = 10
n_jobs = 100

rf_model = RandomForestRegressor(
    n_estimators=n_estimators,
    random_state=42,
    n_jobs=n_jobs,
)

print("\nСтарт обучения модели...")

cpu_before = process.cpu_times()
start_time = time.perf_counter()
monitor_thread = threading.Thread(
    target=monitor_cpu,
    daemon=True,
)
monitor_thread.start()

# Вот туть обучаем:
rf_model.fit(X_train, y_train)

monitoring = False
monitor_thread.join()
end_time = time.perf_counter()
cpu_after = process.cpu_times()

# Метрики производительности
wall_time = end_time - start_time
cpu_time = (
    cpu_after.user
    + cpu_after.system
    - cpu_before.user
    - cpu_before.system
)
avg_cpu = (
    sum(cpu_samples) / len(cpu_samples)
    if cpu_samples
    else 0
)
max_cpu = (
    max(cpu_samples)
    if cpu_samples
    else 0
)



print(f"Wall time: {wall_time:.3f} s")
print(f"CPU time: {cpu_time:.3f} s")
print(f"CPU avg : {avg_cpu:.2f}%")
print(f"CPU max : {max_cpu:.2f}%")

print("\nНаучил лес")


# Предсказание
prediction_start = time.perf_counter()
predictions = rf_model.predict(X_test)
prediction_end = time.perf_counter()
prediction_time = prediction_end - prediction_start
print(
    f"Время предсказания: "
    f"{prediction_time:.6f} s"
)
# Метрики качества модели
rmse = root_mean_squared_error(
    y_test,
    predictions,
)
mae = mean_absolute_error(
    y_test,
    predictions,
)
r2 = r2_score(
    y_test,
    predictions,
)
rmse_relative = rmse / y_test.mean()
mae_relative = mae / y_test.mean()
mape = np.mean(
    np.abs(
        (predictions - y_test)
        / y_test
    )
)
smape = (
    np.mean(
        np.abs(predictions - y_test)
    )
    /
    np.mean(
        predictions + y_test
    )
)
results = {
    "rmse": rmse,
    "rmse_relative": rmse_relative,
    "mae": mae,
    "mae_relative": mae_relative,
    "mape": mape,
    "smape": smape,
    "r2": r2,
}

print(
    f"{n_estimators} деревьев, "
    f"{n_jobs} потоков"
)

for metric_name, value in results.items():
    print(f"{metric_name}: {value}")
