import webbrowser
from PIL import Image

lat = 18.29999
long = -64.824997

def open_google_maps(lat, lon, zoom=15):
    """
    Opens Google Maps in the default browser at the specified latitude & longitude.
    zoom: (int) optional, typically between 5–20
    """
    url = f"https://www.google.com/maps/@{lat},{lon},{zoom}z"
    webbrowser.open(url)

# Example usage:
open_google_maps(lat, long) # Place

def show_image(path):
    img = Image.open(path)
    img.show()     # opens in default OS image viewer

# Example:
show_image("DOES HE KNOW.png")
show_image("anime.png")
show_image("download.jpg")
# show_image("Well at least Im not drinking brine.mp4")
# pygame.mixer.init()
# pygame.mixer.music.load("POP OUT.wav")
# pygame.mixer.music.play()