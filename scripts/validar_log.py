import glob
import os
import re
import sys

INVARIANTES_ESPERADOS = 200

# Una sola regex con los 3 T-invariantes como alternativas:
#   Tarjeta: T0 T1 T2 T3 T9 | Alto riesgo: T0 T4 T5 T9 | Transferencia: T0 T6 T7 T8 T9
# Los grupos guardan lo intercalado entre las transiciones del invariante.
REGEX = (r'\bT0 (.*?)(?:\bT1 (.*?)\bT2 (.*?)\bT3 |\bT4 (.*?)\bT5 |\bT6 (.*?)\bT7 (.*?)\bT8 )'
         r'(.*?)\bT9 ')
REEMPLAZO = r'\1\2\3\4\5\6\7'


def ultimo_log():
    logs = glob.glob(os.path.join('resultados', 'disparos_*.log'))
    return max(logs, key=os.path.getmtime) if logs else None


def main():
    ruta = sys.argv[1] if len(sys.argv) > 1 else ultimo_log()
    if not ruta or not os.path.exists(ruta):
        print('No se encontro el log. Uso: python validar_log.py resultados/disparos_xxx.log')
        sys.exit(1)

    with open(ruta, encoding='utf-8') as f:
        tokens = re.findall(r'\bT[0-9]+\b', f.read())
    line = ' '.join(tokens) + ' '

    print('Archivo:', ruta)
    print('Comienzo')
    total = 0
    pasada = 0
    while True:
        pasada += 1
        line, n = re.subn(REGEX, REEMPLAZO, line)
        total += n
        print('Pasada', pasada, '-> invariantes extraidos:', n)
        if n == 0:
            break

    resto = line.strip()
    if resto:
        print('El test finalizo FAIL, han sobrado:', resto)
        sys.exit(1)
    if total != INVARIANTES_ESPERADOS:
        print('El test finalizo FAIL, se esperaban', INVARIANTES_ESPERADOS, 'invariantes y hubo', total)
        sys.exit(1)
    print('El test finalizo OK:', total, 'invariantes')


if __name__ == '__main__':
    main()
