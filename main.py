"""
Crypto Market Scanner — learning project
Uses CoinPaprika's public market-data API (free tier, no API key).
Displays aggregated USD price, 24-hour change, and 24-hour volume.
This is informational only; it does not place trades or give buy/sell signals.
"""

import json
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen

COINS = ["BTC", "ETH", "VELVET", "ASTER", "STRK"]
BASE_URL = "https://api.coinpaprika.com/v1"


def get_json(url):
    request = Request(
        url,
        headers={"User-Agent": "crypto-market-scanner-learning/1.0"},
    )
    with urlopen(request, timeout=20) as response:
        return json.loads(response.read().decode("utf-8"))


def find_coin_id(symbol):
    query = urlencode({"q": symbol, "c": "currencies", "limit": 20})
    results = get_json(f"{BASE_URL}/search/?{query}")
    currencies = results.get("currencies", [])

    # Match the symbol exactly to avoid confusing similarly named assets.
    matches = [
        coin for coin in currencies
        if coin.get("symbol", "").upper() == symbol
        and coin.get("is_active", True)
    ]

    if not matches:
        return None

    # If a symbol is shared, prefer the highest-ranked listed asset.
    matches.sort(key=lambda coin: coin.get("rank") or 999999)
    return matches[0]["id"]


def get_ticker(coin_id):
    return get_json(f"{BASE_URL}/tickers/{coin_id}?quotes=USD")


def main():
    print("=== CRYPTO MARKET SCANNER ===")
    print("Source: CoinPaprika | Aggregated market data | USD")
    print("-" * 78)

    for symbol in COINS:
        try:
            coin_id = find_coin_id(symbol)
            if not coin_id:
                print(f"{symbol:10} Not found in CoinPaprika catalogue.")
                continue

            data = get_ticker(coin_id)
            usd = data["quotes"]["USD"]

            price = float(usd["price"])
            change = float(usd.get("percent_change_24h") or 0)
            volume = float(usd.get("volume_24h") or 0)

            print(
                f"{symbol:10} price={price:,.8g} USD | "
                f"24h change: {change:+.2f}% | "
                f"24h volume: {volume:,.0f} USD"
            )
            print(f"           Coin: {data.get('name', symbol)} | ID: {coin_id}")

        except HTTPError as error:
            print(f"{symbol:10} API HTTP error: {error.code}")
        except (URLError, TimeoutError) as error:
            print(f"{symbol:10} Network error: {error}")
        except (KeyError, TypeError, ValueError, json.JSONDecodeError) as error:
            print(f"{symbol:10} Could not read market data: {error}")

    print("-" * 78)
    print("Note: Aggregated data may differ from exchange prices and can be delayed.")
    print("For learning only; this output is not a buy/sell signal.")


if __name__ == "__main__":
    main()
