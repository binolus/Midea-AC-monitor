import asyncio
import getpass
import json
from pathlib import Path
from msmart.cloud import NetHomePlusCloud, SmartHomeCloud
from msmart.device import AirConditioner
from msmart.discover import Discover
from msmart.lan import Security

DEFAULT_IP = "192.168.1.100"
CONFIG_PATH = Path(__file__).parent / "config.json"
RESULT_PATH = Path(__file__).parent / "probe_result.json"


async def fetch_token_and_key(dev: AirConditioner, account: str, password: str) -> tuple[str, str]:
    clouds = [
        ("SmartHome Global", SmartHomeCloud(account=account, password=password)),
        ("SmartHome China", SmartHomeCloud(account=account, password=password, use_china_server=True)),
        ("NetHomePlus", NetHomePlusCloud(account=account, password=password)),
    ]

    last_err = None
    for name, cloud in clouds:
        try:
            print(f"[Cloud] Mencoba login ke {name}...")
            await cloud.login()
            print(f"[Cloud] Login {name} berhasil. Mengambil token & key...")
            for endian in ("little", "big"):
                udpid = Security.udpid(dev.id.to_bytes(6, endian)).hex()
                try:
                    token, key = await cloud.get_token(udpid, dev.id)
                    await dev.authenticate(token, key)
                    print(f"[LAN] Autentikasi lokal berhasil ({name}, endian={endian})!")
                    return token, key
                except Exception as e:
                    last_err = e
        except Exception as e:
            print(f"[Cloud] {name} gagal: {e}")
            last_err = e

    raise RuntimeError(f"Gagal ambil token/key dari semua cloud. Error terakhir: {last_err}")


async def main() -> None:
    ip = DEFAULT_IP
    cfg = {}
    if CONFIG_PATH.exists():
        cfg = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
        ip = cfg.get("ip", DEFAULT_IP)

    print(f"[LAN] Discovery ke {ip}...")
    dev = await Discover.discover_single(ip, auto_connect=False)
    if dev is None:
        raise RuntimeError(f"Perangkat tidak ditemukan di {ip}. Pastikan PC & AC satu Wi-Fi.")

    assert isinstance(dev, AirConditioner)
    print(f"[LAN] Ditemukan: name={dev.name} id={dev.id} sn={dev.sn} version=v{dev.version}")

    token = cfg.get("token")
    key = cfg.get("key")

    if token and key:
        print("[LAN] Memakai token & key tersimpan di config.json...")
        try:
            await dev.authenticate(token, key)
        except Exception as e:
            print(f"[LAN] Token tersimpan gagal ({e}), login ulang...")
            token = None
            key = None

    if not token or not key:
        print("\nMasukkan akun Midea SmartHome (hanya dipakai sekali, password TIDAK disimpan):")
        account = input("Email / Username: ").strip()
        password = getpass.getpass("Password: ")
        token, key = await fetch_token_and_key(dev, account, password)
        cfg = {
            "ip": dev.ip,
            "port": dev.port,
            "id": dev.id,
            "sn": dev.sn,
            "name": dev.name,
            "version": dev.version,
            "token": token,
            "key": key,
        }
        CONFIG_PATH.write_text(json.dumps(cfg, indent=2), encoding="utf-8")
        print(f"[OK] Token & key disimpan ke {CONFIG_PATH}")

    print("\n[LAN] Membaca kapabilitas & semua grup sensor AC...")
    await dev.get_capabilities()
    dev.enable_energy_usage_requests = True
    dev.enable_group1_data_requests = True
    dev.enable_group2_data_requests = True
    dev.enable_group5_data_requests = True
    dev.enable_group7_data_requests = True
    dev.enable_group11_data_requests = True
    await dev.refresh()

    fmt_bcd = AirConditioner.EnergyDataFormat.BCD
    fmt_bin = AirConditioner.EnergyDataFormat.BINARY

    data = {
        "device": {
            "ip": dev.ip,
            "id": dev.id,
            "sn": dev.sn,
            "name": dev.name,
        },
        "energy_bcd": {
            "real_time_power_w": dev.get_real_time_power_usage(fmt_bcd),
            "current_energy_kwh": dev.get_current_energy_usage(fmt_bcd),
            "total_energy_kwh": dev.get_total_energy_usage(fmt_bcd),
        },
        "energy_binary": {
            "real_time_power_w": dev.get_real_time_power_usage(fmt_bin),
            "current_energy_kwh": dev.get_current_energy_usage(fmt_bin),
            "total_energy_kwh": dev.get_total_energy_usage(fmt_bin),
        },
        "outdoor_unit_power_w": dev.outdoor_unit_power,
        "state": dev.to_dict(),
        "capabilities": dev.capabilities_dict(),
    }

    RESULT_PATH.write_text(json.dumps(data, indent=2, default=str), encoding="utf-8")

    print("\n================ HASIL SENSOR AC ================")
    print(f"Power Status        : {'ON' if dev.power_state else 'OFF'}")
    print(f"Mode / Fan          : {dev.operational_mode.name} / {dev.fan_speed.name}")
    print(f"Target Temp         : {dev.target_temperature} °C")
    print(f"Indoor Temp         : {dev.indoor_temperature} °C")
    print(f"Outdoor Temp        : {dev.outdoor_temperature} °C")
    print(f"Indoor Humidity     : {dev.indoor_humidity} %")
    print("--- Daya & Energi ---")
    print(f"Real-time Watt (BCD): {data['energy_bcd']['real_time_power_w']} W")
    print(f"Real-time Watt (BIN): {data['energy_binary']['real_time_power_w']} W")
    print(f"Outdoor Power (G7)  : {dev.outdoor_unit_power} W")
    print(f"Current Energy BCD  : {data['energy_bcd']['current_energy_kwh']} kWh")
    print(f"Total Energy BCD    : {data['energy_bcd']['total_energy_kwh']} kWh")
    print(f"Total Energy BIN    : {data['energy_binary']['total_energy_kwh']} kWh")
    print("--- Diagnostik Kompresor & Koil ---")
    print(f"Kompresor Freq      : {dev.compressor_frequency} Hz (Target: {dev.target_compressor_frequency} Hz)")
    print(f"Kompresor Current   : {dev.compressor_current} A")
    print(f"Kompresor Voltage   : {dev.compressor_voltage} V")
    print(f"Indoor Coil (T2)    : {dev.indoor_coil_temperature} °C")
    print(f"Outdoor Coil (T3)   : {dev.outdoor_coil_temperature} °C")
    print(f"Discharge Pipe (TP) : {dev.discharge_pipe_temperature} °C")
    print(f"Indoor Fan RPM      : {dev.indoor_fan_speed} RPM")
    print(f"Outdoor Fan Speed   : {dev.outdoor_fan_speed}")
    print("=================================================")
    print(f"Dump lengkap disimpan ke: {RESULT_PATH}")


if __name__ == "__main__":
    asyncio.run(main())
