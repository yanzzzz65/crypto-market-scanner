"""
Crypto Market Scanner — beginner learning project
Reads public 24-hour ticker data from Binance. No API key is needed.
This script only displays market data; it does not place trades.
"""

import json
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

SYMBOLS = ["BTCUSDT", "ETHUSDT", "VELVETUSDT", "ASTERUSDT", "STRKUSDT"]
API_URL = "https://api.binance.com/api/v3/ticker/24hr"


def get_ticker(symbol):
    request = Request(
        f"{API_URL}?symbol={symbol}",
        headers={"User-Agent": "crypto-market-scanner-learning/1.0"},
    )
    with urlopen(request, timeout=15) as response:
        return json.loads(response.read().decode("utf-8"))


def main():
    print("=== CRYPTO MARKET SCANNER ===")
    print("Public Binance Spot data | 24-hour snapshot")
    print("-" * 62)

    for symbol in SYMBOLS:
        try:
            data = get_ticker(symbol)
            price = float(data["lastPrice"])
            change = float(data["priceChangePercent"])
            volume = float(data["quoteVolume"])

            print(
                f"{symbol:12} price={price:.8g} | "
                f"24h={change:+.2f}% | quote volume={volume:,.2f} USDT"
            )
        except HTTPError as error:
            if error.code == 400:
                print(f"{symbol:12} Spot pair unavailable on Binance.")
            else:
                print(f"{symbol:12} HTTP error: {error.code}")
        except (URLError, TimeoutError) as error:
            print(f"{symbol:12} Network error: {error}")
        except (KeyError, ValueError, json.JSONDecodeError) as error:
            print(f"{symbol:12} Could not read market data: {error}")

    print("-" * 62)
    print("Note: Data is informational, may be delayed, and is not a trade signal.")


if __name__ == "__main__":
    main()
