"""Tells words on screen from keys, headers and codes, which must never be translated."""
import re
CODE=re.compile(
    r'AIza.*'                        # Google API keys
    r'|[A-Z0-9]+(?:_[A-Z0-9]+)+'     # CONSTANT_NAMES
    r'|UC[\w\[\]{}-]{10,}'           # YouTube channel ids, and the pattern for them
    r'|(?:X|Sec)-[\w-]+'             # request headers
    r'|SAPISID\w*'                   # cookie names
    r'|(?:Mozilla|Starboard)/.*'     # browser names
    r'|(?=\S*[0-9])(?=\S*[a-z])(?=\S*[A-Z])[\w-]{16,}',  # other keys
    re.DOTALL)
def is_code(text):return CODE.fullmatch(text.strip()) is not None
