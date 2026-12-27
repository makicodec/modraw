"""Primeiro passo, uma vez só: leva cada músculo do Écorché, inteiro, para a postura do corpo médio."""
from base import *
P=carry(); pickle.dump(P,open('out/P.pkl','wb')); say('levados',len(P))
